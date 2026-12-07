import json
import sys
import tomllib
from pathlib import Path

CASES = Path(__file__).resolve().parent / "bench-commands.toml"
DATA_FORMAT = 121


def load() -> dict:
    bench = tomllib.loads(CASES.read_text(encoding="utf-8"))
    for key in ("setup", "markers", "cases"):
        if key not in bench:
            raise SystemExit(f"bench-commands.toml needs {key}")
    for case in bench["cases"]:
        for key in ("name", "lines", "repeat"):
            if key not in case:
                raise SystemExit(f"a case in bench-commands.toml needs {key}")
    return bench


def case_lines(case: dict) -> list[str]:
    lines = case["lines"] * case["repeat"]
    if "then" in case:
        lines = (lines + [case["then"]]) * case.get("rounds", 1)
    return lines


def write(world: Path, bench: dict) -> None:
    pack = world / "datapacks" / "bench"
    functions = pack / "data" / "bench" / "function"
    tags = pack / "data" / "minecraft" / "tags" / "function"
    functions.mkdir(parents=True, exist_ok=True)
    tags.mkdir(parents=True, exist_ok=True)
    (pack / "pack.mcmeta").write_text(json.dumps({"pack": {"description": "bench", "min_format": DATA_FORMAT, "max_format": DATA_FORMAT}}), encoding="utf-8")
    (tags / "tick.json").write_text(json.dumps({"values": ["bench:tick"]}), encoding="utf-8")
    markers = [f'summon marker {index % 7} 64 {index // 7} {{Tags:["m","k{index % 5}"],data:{{n:{index}}}}}' for index in range(bench["markers"])]
    setup = bench["setup"] + markers + ["scoreboard players set @e[tag=m] v 3"]
    (functions / "setup.mcfunction").write_text("\n".join(setup) + "\n", encoding="utf-8")
    (functions / "one.mcfunction").write_text("scoreboard players add #c v 1\n", encoding="utf-8")
    (functions / "macro.mcfunction").write_text("$scoreboard players add #$(furniture_type) v 1\n", encoding="utf-8")
    dispatch = []
    for number, case in enumerate(bench["cases"], start=1):
        (functions / f"c_{number}.mcfunction").write_text("\n".join(case_lines(case)) + "\n", encoding="utf-8")
        run = f"function bench:c_{number}"
        if "context" in case:
            run = f"execute as @e[tag={case['context']},limit=1] run {run}"
        dispatch.append(f"execute if score #case case matches {number} run {run}")
    (functions / "tick.mcfunction").write_text("\n".join(dispatch) + "\n", encoding="utf-8")


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: bench-commands.py <world folder>")
    bench = load()
    write(Path(sys.argv[1]), bench)
    for case in bench["cases"]:
        print(case["name"])


main()
