#!/usr/bin/env python3
"""Run a real CLI session and save each command's output as a terminal-style PNG in docs/stage2/screenshots/cli.

Uses a throwaway H2 database and session directory, so ~/.careerpilot is untouched. The AI provider comes from .env
(LLM_PROVIDER, LLM_API_KEY) unless --llm mock is passed. Needs the built jar (mvn -q package -DskipTests) and Chrome.
Usage: python3 tools/capture_cli_screens.py [--llm mock]
"""
import html
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "stage2" / "screenshots" / "cli"
JAR = ROOT / "careerpilot-cli" / "target" / "careerpilot-cli-2.0.0.jar"
JAVA = os.environ.get("JAVA_HOME", "/opt/homebrew/opt/openjdk@17") + "/bin/java"
CHROME = next((c for c in ["/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", "/Applications/Chromium.app/Contents/MacOS/Chromium"] if Path(c).exists()), None)
TMP = Path(tempfile.mkdtemp(prefix="cp-shots-"))
ENV = {**os.environ, "CAREERPILOT_HOME": str(TMP), "DATABASE_URL": f"jdbc:h2:file:{TMP}/db"}
EXTRA = ["--llm", "mock"] if "--llm" in sys.argv else []


def run(args, stdin=None):
    p = subprocess.run([JAVA, "-jar", str(JAR), *EXTRA, *args], cwd=ROOT, env=ENV, input=stdin, capture_output=True, text=True, timeout=300)
    return (p.stdout + p.stderr).rstrip()


def first_id(text, needle=""):
    for line in text.splitlines():
        if needle in line and (m := re.match(r"\s*([0-9a-f]{8})\b", line)):
            return m.group(1)
    raise SystemExit(f"no id with '{needle}' in:\n{text}")


def png(name, shown, output, width=1000):
    """shown is the command as the student would type it; output is what it printed."""
    lines = output.splitlines()[:28]
    body = f'<span class="p">$</span> {html.escape(shown)}\n' + html.escape("\n".join(lines))
    page = (f'<html><body style="margin:0;background:#1e1f24"><pre style="margin:0;padding:18px 22px;color:#e6e6e6;'
            f'font:14px/1.45 Menlo,monospace;white-space:pre-wrap;width:{width - 44}px">{body}</pre>'
            '<style>.p{color:#7ee787}</style></body></html>')
    tmp = TMP / f"{name}.html"
    tmp.write_text(page, encoding="utf-8")
    rows = sum(max(1, -(-len(l) // 112)) for l in [shown, *lines])  # about 112 characters fit on one row
    height = 40 + 21 * rows
    OUT.mkdir(parents=True, exist_ok=True)
    subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--window-size={width},{height}",
                    f"--screenshot={OUT / (name + '.png')}", tmp.as_uri()], check=True, capture_output=True)
    print("wrote", OUT / (name + ".png"))
    return output


def step(name, args, stdin=None, shown=None):
    out = run(args, stdin)
    return png(name, shown or "careerpilot " + " ".join(args), out)


def main():
    if not JAR.exists() or not CHROME:
        raise SystemExit("build the jar first (mvn -q package -DskipTests) and install Chrome")
    step("00-register", ["register", "--email", "demo@my.yorku.ca", "--name", "Demo Student", "--password", "password123"])
    step("f03-goal", ["profile", "goal-set", "--type", "COOP", "--term", "Summer 2027", "--roles", "backend,data"])
    step("f02-resume-import", ["profile", "resume", "samples/resume.txt"])
    pending = run(["profile", "fact-list", "--pending"])
    ids = re.findall(r"^\s*([0-9a-f]{8})\b", pending, re.M)
    run(["profile", "fact-verify", *ids])
    step("f01-facts", ["profile", "fact-list"])
    step("f05-import", ["jobs", "import-file", "samples/jobs.csv"])
    jobs = step("f08-jobs-list", ["jobs", "list"])
    job = first_id(jobs, "Backend")
    step("f07-analyze", ["jobs", "analyze", job])
    step("f08-match", ["jobs", "match", job])
    task = TMP / "task.txt"
    task.write_text("Prepare my application for the Acme backend co-op\n", encoding="utf-8")
    run_out = step("f16-agent-file", ["agent", "run", "--input", str(task), "--job", job],
                   shown="careerpilot agent run --input task.txt --job " + job)
    step("f16-agent-stdin", ["agent", "run", "-i", "-"], stdin="Rank my saved jobs and shortlist the best fits\n",
         shown='echo "Rank my saved jobs and shortlist the best fits" | careerpilot agent run -i -')
    if m := re.search(r"agent approve ([0-9a-f]{8})", run_out):
        step("f16-agent-approve", ["agent", "approve", m.group(1)])
    apps = step("f13-apps-list", ["apps", "list"])
    app = first_id(apps)
    step("f13-act-submit", ["apps", "act", app, "submit"])
    step("f10-resume", ["docs", "resume", app, "--out", str(TMP / "resume.pdf")])
    step("f11-cover-letter", ["docs", "cover-letter", app, "--out", str(TMP / "cover.pdf")])
    step("f12-package", ["docs", "package", app, "--out", str(TMP / "package.zip")])
    step("f14-email-upload", ["email", "upload", "samples/emails/interview-invitation.eml", "samples/emails/rejection.eml"])
    step("f14-email-events", ["email", "events"])
    step("f15-notifications", ["notifications"])
    step("f17-interview-prepare", ["interview", "prepare", app])
    step("f19-analytics", ["analytics"])
    step("llm-check", ["llm-check"])
    step("help", ["--help"])


if __name__ == "__main__":
    main()
