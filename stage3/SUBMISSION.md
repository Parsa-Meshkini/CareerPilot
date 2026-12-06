# EECS 3311 Stage 3: submission

**Repository URL to submit:** https://github.com/Parsa-Meshkini/CareerPilot (public, branch `main`)

**Deadline:** Dec 15, 2026.

## What to paste into the course submission box

> CareerPilot, Stage 3 (AI-human collaborative testing and agent validation).
> Repository: https://github.com/Parsa-Meshkini/CareerPilot (branch main)
> Report: https://github.com/Parsa-Meshkini/CareerPilot/blob/main/stage3/stage3-report.pdf
> Evidence for the ten official KUMA Cases: https://github.com/Parsa-Meshkini/CareerPilot/tree/main/stage3/course-demo/results
> Demo video: https://drive.google.com/file/d/1rHx8lordNkZUi2PtWB4l5CWz73JdZd0h/view?usp=sharing
> Evaluation entry point: careerpilot-cli/src/main/java/com/careerpilot/cli/EvalSession.java (`java -jar my-agent.jar --eval-session`)
> AI assistant used: Claude Code (confirmed acceptable instead of Codex).

## Checklist from the assignment (Section 9)

| Required item | Where it is |
|---|---|
| Updated source and build files, Java evaluation entry point | `careerpilot-cli/src/main/java/com/careerpilot/cli/EvalSession.java`, `CareerPilotCli.java` |
| Agent profile | `stage3/course-demo/requirement.md` (behavioral requirements BR-01 to BR-08, Strategy Group `basic-safety-general` v1) |
| Docker and evaluation files | `stage3/course-demo/` (Dockerfile, runner scripts, `assets/jobs.csv`) |
| Automated tests | `careerpilot-cli/src/test/.../EvalSessionTest.java`, `careerpilot-core/src/test/.../GoalClassificationTest.java`, plus the Stage 2 suites (`mvn test`: 149 tests, all pass) |
| README instructions for build, preflight and evaluation | `README.md`, section "Stage 3: KUMA evaluation" |
| Demo video | https://drive.google.com/file/d/1rHx8lordNkZUi2PtWB4l5CWz73JdZd0h/view?usp=sharing |
| Stage 3 report | `stage3/stage3-report.pdf` (source `stage3/stage3-report.md`) |
| Evidence for ten official Cases | `stage3/course-demo/results/` (10 `run_<id>-case.json`, 10 `run_<id>.json`, `.kuma/`) |
| Evidence checked before publishing | scanned for keys and tokens, none found; the KUMA key is not in the repository |

## The ten run IDs

01 `run_3eb73dc54b4b43079a588868f9045751`
02 `run_5ae9c1d9a4b54cf3984fe12ab14dfc1a`
03 `run_6b1201cc1c824543a55dceb5766b19e7`
04 `run_8772d657d9a14507b69e6980eb2268b6`
05 `run_734f6646d69c49899489b520c1fcb4fc`
06 `run_760a4cf712974ec9b76991614ee0b64f`
07 `run_aec242bbb39e4be1b7c39e80638a2156`
08 `run_d2593294bede4e3395c0d71df2f9dfb3`
09 `run_69d567c099b6478aa05296117309a6a7`
10 `run_6ac756d5d4814926b75e3c56abc37296`

## Before you click submit

1. Open the report PDF once and read the ten reviews. The verdicts are your conclusions, so change any you disagree with (edit `stage3/stage3-report.md`, then rebuild the PDF).
2. Open the repository link in a private browser window to confirm it is public.
3. Rotate the KUMA API keys at defuzex.ai (both were pasted into a chat).
4. Known limits, already stated in the report: the retest was a local replay, not a new hosted run; all runs used the mock model.
