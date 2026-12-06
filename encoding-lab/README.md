# Encoding and number lab

Choose one implementation that matches your selected language track. The shared sample text is `中😀`.

Expected text measurements:

| Language | UTF-8 bytes | UTF-8 hex bytes | Unicode code points | Native string length units |
| --- | ---: | --- | ---: | ---: |
| Python | 7 | `E4B8ADF09F9880` | 2 | 2 code points |
| Go | 7 | `E4B8ADF09F9880` | 2 | 7 bytes |
| Node.js | 7 | `E4B8ADF09F9880` | 2 | 3 UTF-16 code units |
| Java | 7 | `E4B8ADF09F9880` | 2 | 3 UTF-16 code units |

The hex output shows the actual UTF-8 bytes: `E4 B8 AD` encodes `中`, and `F0 9F 98 80` encodes `😀`. Hex is only a readable way to display byte values; it is not a character count or a memory address.

The integer `0x01020304` is also serialized twice. Big-endian writes the most significant byte first (`01 02 03 04`); little-endian writes the least significant byte first (`04 03 02 01`). The lab uses explicit serialization APIs, so these results describe the chosen byte formats, not the machine's in-memory layout. Network protocols and file formats define their own byte order; code must follow that contract.

The lab prints the eight bits for unsigned `13` (`00001101`) and signed `-13` (`F3`), then repeats the comparison with unsigned `25` (`00011001`) and signed `-25` (`E7`). In 8-bit two's complement, invert `00001101` to get `11110010`, then add one to get `11110011` (`F3`). For `-25`, invert `00011001` to get `11100110`, then add one to get `11100111` (`E7`). The same bits mean `243`/`231` when read as unsigned and `-13`/`-25` when read as signed. An unsigned 8-bit value ranges from 0 to 255; a signed 8-bit two's-complement value ranges from -128 to 127. This describes the selected 8-bit representation only; overflow behavior of arithmetic differs by language and type, so the lab does not use overflow as a cross-language contract.

For `0.1 + 0.2`, each runtime also reports the binary64 bit pattern `3FD3333333333334`. This is the stored IEEE 754 value for the computed result, not the decimal text printed by the runtime. It makes the approximation visible without claiming that every decimal fraction has an exact binary representation.

The lab also adds one to `2^53` using an exact integer type, then converts the two adjacent integers to binary64. The exact sum is `9007199254740993`, while the two converted binary64 values compare equal. JavaScript `Number` and other binary64 consumers therefore cannot safely carry arbitrary 64-bit database IDs as numbers; use an exact integer type where available or a documented string representation at JSON boundaries.

The Node.js tests also parse a JSON object whose `id` is `9007199254740993`; `JSON.parse` returns `9007199254740992`. See RFC 8259 section 6 for the interoperable integer range. Other runtimes and JSON libraries may retain integers differently, so test the actual decoder and target type used by your project.

The float example uses `0.1 + 0.2` and intentionally differs from the literal `0.3` in binary floating-point. The integer example adds 10 and 20 minor units exactly. This is a representation exercise, not a production money type: real monetary code must also define currency, scale, rounding and validation rules.

Every implementation has a test. Run the commands in `PLATFORM_COMMANDS.md` from the corresponding language directory. Pass `../sample.txt` to read the same UTF-8 fixture on all tracks. The fixture includes a final newline, so its file byte size is 8 while the trimmed text's UTF-8 length is 7. Do not compare formatted float output across runtimes; each test checks the behavior relevant to the lesson.

The tests also distinguish precomposed `é` (one code point) from `e` plus U+0301 (two). Visible glyph count, Unicode code points, native string units, UTF-8 bytes and model tokens are separate measurements; no implicit normalization or tokenizer is implemented here.

For the stage-2 return exercise, use the four synthetic UTF-8 JSON files in `fixtures/` against your already completed language HTTP course. Subject limits are 160 Unicode code points and body limits are 800. Expected statuses for subject-160, subject-161, body-800, body-801 and subject-160 again are 200, 400, 200, 400 and 200. Java uses `/api/ticket-preview`; other tracks use `/ticket-preview`. All must preserve the existing task list. The local encoding lab does not start that business service itself.

Python, Go and Node.js tests exercise their actual standard-library JSON decoders with the large ID. Go's `map[string]any` defaults to `float64`; a typed `int64` field or `UseNumber` followed by `Int64` retains the integer. Python's default integer remains exact, while converting it to `float` loses this unit. Node.js preserves a string ID until an explicit lossy `Number` conversion. Java's tests cover `long` and `double` parsing, without claiming JSON decoder coverage; Java's real HTTP exercise instead uses the earlier Spring/Jackson endpoint to check text length. Test target types explicitly in any project that carries large IDs.
