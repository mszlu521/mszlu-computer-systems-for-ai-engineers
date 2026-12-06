# Run the encoding lab

From the extracted ZIP root, enter `encoding-lab/python`, `encoding-lab/java`, `encoding-lab/go` or `encoding-lab/node`. Choose one track. The examples use only runtime standard libraries. Record the actual Windows/Linux tool versions; macOS commands are provided but native verification is optional and is not implied by their presence.

## Python

Windows PowerShell:

```powershell
py -3 -m unittest -v
py -3 encoding_lab.py ../sample.txt
```

macOS/Linux:

```sh
python3 -m unittest -v
python3 encoding_lab.py ../sample.txt
```

## Go

Windows PowerShell, macOS and Linux:

```text
go test ./...
go run . ../sample.txt
```

## Node.js

Windows PowerShell, macOS and Linux:

```text
node --test
node encoding-lab.mjs ../sample.txt
```

## Java

Use JDK 17 or newer for the record syntax in this example.

Windows PowerShell:

```powershell
javac -encoding UTF-8 EncodingLab.java EncodingLabTest.java
if ($LASTEXITCODE -ne 0) { throw 'Encoding lab compilation failed' }
java EncodingLabTest
java EncodingLab ../sample.txt
```

macOS/Linux:

```sh
javac -encoding UTF-8 EncodingLab.java EncodingLabTest.java && java EncodingLabTest && java EncodingLab ../sample.txt
```

Successful tests report four test cases in Python, Go and Node.js, and `PASS 22 encoding and number checks` in Java. The JSON tests in Python, Go and Node.js use those runtimes' actual standard-library decoders. Java has no built-in JSON decoder; its standard-library checks compare exact `long` parsing with `double` parsing, not a Jackson JSON round trip. The lesson separately uses the existing Java HTTP course's Jackson endpoint for Unicode boundary checks. Output encoding and decimal formatting may vary; compare measured values, not whitespace or printed floating-point digits.

`fixtures/subject-160.json`, `subject-161.json`, `body-800.json` and `body-801.json` live under `encoding-lab/` in the archive. They are synthetic input for the already completed stage-1 HTTP course. See lesson 01 for the loopback-only requests and expected accepted/rejected boundaries. No model, credentials or real user data is involved.
