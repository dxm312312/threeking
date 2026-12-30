from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
KT = ROOT / "core" / "src" / "main" / "kotlin" / "com" / "example" / "threeking" / "ink" / "LandMask.kt"
OUT = ROOT / "godot" / "data"


def rows(text: str) -> list[str]:
    return re.findall(r'"([.#]+)"', text)


def main() -> None:
    source = KT.read_text(encoding="utf-8")
    land_part, neighbor_part = source.split("val neighbor:", 1)
    land = rows(land_part)
    neighbor = rows(neighbor_part)
    if len(land) != 128 or len(neighbor) != 128:
        raise SystemExit(f"mask rows {len(land)} {len(neighbor)}")
    if any(len(row) != 128 for row in land + neighbor):
        raise SystemExit("mask row width")
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "land_mask.txt").write_text("\n".join(land) + "\n", encoding="utf-8", newline="\n")
    (OUT / "neighbor_mask.txt").write_text("\n".join(neighbor) + "\n", encoding="utf-8", newline="\n")
    print("wrote masks")


if __name__ == "__main__":
    main()
