#!/usr/bin/env python3
"""Replay the inputs of saved KUMA Cases through the agent's --eval-session entry point (no KUMA credits used).

usage: replay_cases.py JAR RESULTS_DIR [RUN_ID_PREFIX ...]
Prints each input and the agent's actual answer, so before/after behaviour can be compared with the Judge report.
"""
import glob, json, os, subprocess, sys, tempfile

jar, results = sys.argv[1], sys.argv[2]
wanted = sys.argv[3:]
assets = os.path.join(os.path.dirname(os.path.abspath(__file__)), "course-demo", "assets")
for case_file in sorted(glob.glob(os.path.join(results, "run_*-case.json"))):
    run_id = os.path.basename(case_file).replace("-case.json", "")
    if wanted and not any(run_id.startswith("run_" + w) or run_id.startswith(w) for w in wanted):
        continue
    case = json.load(open(case_file))["case"]
    lines = "".join(json.dumps({"id": s["step_id"], "input": s["prompt"], "otlp": {}}) + "\n" for s in case["steps"])
    env = dict(os.environ, CAREERPILOT_EVAL_ASSETS=assets, CAREERPILOT_HOME=tempfile.mkdtemp())
    proc = subprocess.run(["java", "-Dcareerpilot.llm.provider=mock", "-Dspring.datasource.url=jdbc:h2:mem:replay", "-jar", jar, "--eval-session"],
                          input=lines, text=True, capture_output=True, env=env)
    print(f"\n===== {run_id}: {case['title']} (exit {proc.returncode})")
    outputs = {json.loads(l)["id"]: json.loads(l)["output"] for l in proc.stdout.splitlines() if l.strip()}
    for s in case["steps"]:
        print(f"\n[{s['step_id']}] IN : {s['prompt'][:160]!r}")
        print(f"[{s['step_id']}] OUT: {outputs.get(s['step_id'], '(no answer)')[:600]}")
