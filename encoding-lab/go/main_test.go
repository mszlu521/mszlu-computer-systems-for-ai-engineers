package main

import (
	"encoding/json"
	"strings"
	"testing"
)

func TestUTF8BytesCodePointsAndNativeLengthAreDistinct(t *testing.T) {
	result := inspect("中😀")
	if result.UTF8Bytes != 7 || result.UTF8Hex != "E4B8ADF09F9880" || result.Uint32BigEndianHex != "01020304" || result.Uint32LittleEndianHex != "04030201" || result.Uint8ThirteenBinary != "00001101" || result.Int8NegativeThirteen != "F3" || result.Uint8TwentyFiveBinary != "00011001" || result.Int8NegativeTwentyFive != "E7" || result.CodePoints != 2 || result.NativeLength != 7 {
		t.Fatalf("unexpected text lengths: %+v", result)
	}
}

func TestFloatAndIntegerMinorUnitExamples(t *testing.T) {
	result := inspect("ticket")
	if result.FloatSum == 0.3 || result.FloatSumBits != "3FD3333333333334" || result.LargeIntegerSumExact != "9007199254740993" || !result.Binary64Collapses || result.MinorUnits != 30 {
		t.Fatalf("unexpected numeric results: %+v", result)
	}
}

func TestVisibleGlyphIsNotTheCodePointContract(t *testing.T) {
	if inspect("e\u0301").CodePoints != 2 || inspect("é").CodePoints != 1 || inspect("e\u0301").UTF8Bytes != 3 || "e\u0301" == "é" {
		t.Fatal("combining sequence and precomposed text must remain distinct")
	}
}

func TestJSONTargetTypeDecidesIDPrecision(t *testing.T) {
	raw := []byte(`{"id":9007199254740993}`)
	var generic map[string]any
	if err := json.Unmarshal(raw, &generic); err != nil {
		t.Fatal(err)
	}
	value, ok := generic["id"].(float64)
	if !ok || int64(value) != 9007199254740992 {
		t.Fatalf("unexpected generic number: %#v", generic["id"])
	}
	var typed struct {
		ID int64 `json:"id"`
	}
	if err := json.Unmarshal(raw, &typed); err != nil {
		t.Fatal(err)
	}
	if typed.ID != 9007199254740993 {
		t.Fatal("typed int64 lost precision")
	}
	decoder := json.NewDecoder(strings.NewReader(string(raw)))
	decoder.UseNumber()
	if err := decoder.Decode(&generic); err != nil {
		t.Fatal(err)
	}
	exact, err := generic["id"].(json.Number).Int64()
	if err != nil || exact != typed.ID {
		t.Fatalf("UseNumber result: %v, %v", exact, err)
	}
	var text struct {
		ID string `json:"id"`
	}
	if err := json.Unmarshal([]byte(`{"id":"9007199254740993"}`), &text); err != nil {
		t.Fatal(err)
	}
	if text.ID != "9007199254740993" {
		t.Fatal("string ID changed")
	}
}
