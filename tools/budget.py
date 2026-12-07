import json
from statistics import median
import re
import sys
import tomllib
from pathlib import Path

BUDGET = Path(__file__).resolve().parent / "budget.toml"
BASELINE = Path.home() / "calcite-bench" / "budget-baseline.json"
FIGURES = (("average", "average tick", "ms"), ("p99", "worst P99", "ms"), ("cpu", "CPU", "% of a core"))


def load_budget() -> dict:
    budget = tomllib.loads(BUDGET.read_text(encoding="utf-8"))
    for key in ("players", "seconds", "runs", "average-tick-ms", "worst-p99-ms", "worse-percent", "quiet-load", "quiet-wait-minutes"):
        if key not in budget:
            raise SystemExit(f"budget.toml needs {key}")
    return budget


def measure(log: Path, report: Path) -> dict:
    text = log.read_text(encoding="utf-8", errors="replace")
    averages = [float(value) for value in re.findall(r"Average time per tick: ([0-9.]+)ms", text)]
    p99s = [float(value) for value in re.findall(r"P99: ([0-9.]+)ms", text)]
    cpu = re.search(r"CPU (\d+)% of one core", report.read_text(encoding="utf-8", errors="replace"))
    if not averages or not p99s or cpu is None:
        raise SystemExit("budget: no measurement, the run answered no tick query")
    return {"average": sum(averages) / len(averages), "p99": max(p99s), "cpu": float(cpu[1])}


def main() -> None:
    budget = load_budget()
    if sys.argv[1] == "load":
        print(budget["players"], budget["seconds"], budget["runs"], budget["quiet-load"], budget["quiet-wait-minutes"])
        return
    files = [Path(argument) for argument in sys.argv[2:] if not argument.startswith("--")]
    runs = [measure(log, report) for log, report in zip(files[::2], files[1::2])]
    measured = {key: median(run[key] for run in runs) for key, _, _ in FIGURES}
    saving = "--save" in sys.argv or not BASELINE.exists()
    baseline = json.loads(BASELINE.read_text(encoding="utf-8")) if BASELINE.exists() else measured
    problems = []
    if measured["average"] > budget["average-tick-ms"]:
        problems.append(f'average tick over {budget["average-tick-ms"]} ms')
    if measured["p99"] > budget["worst-p99-ms"]:
        problems.append(f'worst P99 over {budget["worst-p99-ms"]} ms')
    parts = []
    for key, name, unit in FIGURES:
        change = 100 * (measured[key] / baseline[key] - 1)
        parts.append(f"{name} {measured[key]:.1f} {unit} ({change:+.0f}%)")
        if change > budget["worse-percent"]:
            problems.append(f"{name} {change:.0f}% worse than the baseline")
    verdict = "BROKEN: " + "; ".join(problems) if problems else "ok"
    print(f"budget: {verdict}; {', '.join(parts)}")
    if saving:
        BASELINE.parent.mkdir(parents=True, exist_ok=True)
        BASELINE.write_text(json.dumps(measured), encoding="utf-8")
        print("budget: saved as the baseline")


if __name__ == "__main__":
    main()
