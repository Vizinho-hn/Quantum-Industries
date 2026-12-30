"""Summarize a finished production_line run. CSV columns are separate streams, never paired samples."""
import argparse
import csv
import datetime as dt
import json
import math
import re
from pathlib import Path


def stats(samples):
    if not samples:
        raise ValueError("Missing samples")
    data = sorted(ns / 1_000_000 for ns in samples)
    return {
        "count": len(data),
        "mean_ms": round(sum(data) / len(data), 3),
        **{f"p{p}_ms": round(data[math.ceil(len(data) * p / 100) - 1], 3) for p in (50, 95, 99)},
        "max_ms": round(data[-1], 3),
        **{f"over_{ms}_ms": sum(value > ms for value in data) for ms in (50, 100, 250, 500)},
    }


def pauses(path):
    if not path.is_file():
        return []
    intervals = []
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        match = re.match(r"^\[([^]]+)]\[[^]]+]\[info]\[safepoint].*?Total: (\d+) ns", line)
        if match:
            end = dt.datetime.fromisoformat(match[1]).timestamp() * 1000
            intervals.append((end - int(match[2]) / 1_000_000, end))
    return intervals


def describe(folder, log):
    text = log.read_text(encoding="utf-8", errors="replace")
    marks = {m[1]: (int(m[2]), int(m[3]) if m[3] else None)
             for m in re.finditer(r"QI_TIMING ([\w-]+) wallMs=(\d+)(?: epochMs=(\d+))?", text)}
    verdicts = {m[1].lower(): {k: int(v) for k, v in re.findall(r"(\w+)=(\d+)", m[2])}
                for m in re.finditer(r"QI_LINE PASS (LOCAL|ORBITAL|BATCH) (.*)", text)}
    batch = set(verdicts) == {"batch"}
    if (not batch and set(verdicts) != {"local", "orbital"}) or not (folder / "capture-complete.txt").is_file():
        raise ValueError("Incomplete run. Do not use this result to compare crafting speeds.")
    if not batch and verdicts["local"]["operations"] != verdicts["orbital"]["operations"]:
        raise ValueError("Different amounts of work")
    stops = pauses(folder / "lab-gc.log")
    output = {}
    windows = ("terminal", "idle-batch", "batch", "reopen") if batch else ("terminal", "idle-local", "local", "idle-orbital", "orbital")
    for label in windows:
        wall, start = marks[label]
        section = output[label] = {"window_ms": wall, **verdicts.get(label, {})}
        with (folder / f"line-{label}.csv").open(encoding="utf-8", newline="") as file:
            rows = list(csv.DictReader(file))
        for metric, duration, offset in (("server", "server_work_ns", "server_start_ns"),
                                         ("frames", "client_frame_interval_ns", "client_start_ns")):
            pairs = [(int(row[duration]), int(row.get(offset) or 0)) for row in rows if row[duration]]
            times = [value for value, _ in pairs]
            result = section[metric] = stats(times)
            if metric == "frames":
                result["avg_fps"] = round(len(times) * 1e9 / sum(times), 2)
            if start is not None:
                relevant = [(lo - start, hi - start) for lo, hi in stops if hi > start and lo < start + wall]
                def overlap(pair):
                    ns, t = pair
                    return sum(max(0, min((ns + t) / 1e6, high) - max(t / 1e6, low)) for low, high in relevant)
                worst = max(pairs)
                result["worst_at_ms"] = round(worst[1] / 1e6, 1)
                result["pause_during_worst_ms"] = round(overlap(worst), 1)
                result["over_100_with_pause_25"] = sum(ns > 100_000_000 and overlap((ns, t)) >= 25 for ns, t in pairs)
                if metric == "server" and len(pairs) > 1:
                    section["tick_intervals"] = stats([b[1] - a[1] for a, b in zip(pairs, pairs[1:])])
        if label in verdicts:
            section["tps"] = round(section["ticks"] * 1000 / section.get("requestMs", wall), 2)
    return output


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folder", type=Path)
    parser.add_argument("--log", type=Path, help="Log containing the QI_TIMING and QI_LINE messages")
    args = parser.parse_args()
    print(json.dumps(describe(args.folder, args.log or (args.folder / "logs/latest.log")), indent=2))
