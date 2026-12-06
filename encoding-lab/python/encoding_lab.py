import json
import struct
import sys
from pathlib import Path


def inspect(text: str) -> dict[str, int | float | str]:
    return {
        "utf8_bytes": len(text.encode("utf-8")),
        "utf8_hex": text.encode("utf-8").hex().upper(),
        "uint32_big_endian_hex": struct.pack(">I", 0x01020304).hex().upper(),
        "uint32_little_endian_hex": struct.pack("<I", 0x01020304).hex().upper(),
        "uint8_13_binary": format(13, "08b"),
        "int8_negative_13_hex": struct.pack("b", -13).hex().upper(),
        "uint8_25_binary": format(25, "08b"),
        "int8_negative_25_hex": struct.pack("b", -25).hex().upper(),
        "code_points": len(text),
        "native_length": len(text),
        "float_sum": 0.1 + 0.2,
        "float_sum_bits": struct.pack(">d", 0.1 + 0.2).hex().upper(),
        "large_integer_sum_exact": str(2**53 + 1),
        "binary64_collapses_adjacent_integers": float(2**53) == float(2**53 + 1),
        "minor_units": 10 + 20,
    }


def main() -> None:
    if len(sys.argv) > 1:
        text = Path(sys.argv[1]).read_text(encoding="utf-8").strip()
    else:
        text = "中😀"
    print(json.dumps(inspect(text), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
