package main

import (
	"encoding/binary"
	"encoding/json"
	"fmt"
	"math"
	"os"
	"strings"
	"unicode/utf8"
)

type report struct {
	UTF8Bytes              int     `json:"utf8_bytes"`
	UTF8Hex                string  `json:"utf8_hex"`
	Uint32BigEndianHex     string  `json:"uint32_big_endian_hex"`
	Uint32LittleEndianHex  string  `json:"uint32_little_endian_hex"`
	Uint8ThirteenBinary    string  `json:"uint8_13_binary"`
	Int8NegativeThirteen   string  `json:"int8_negative_13_hex"`
	Uint8TwentyFiveBinary  string  `json:"uint8_25_binary"`
	Int8NegativeTwentyFive string  `json:"int8_negative_25_hex"`
	CodePoints             int     `json:"code_points"`
	NativeLength           int     `json:"native_length"`
	FloatSum               float64 `json:"float_sum"`
	FloatSumBits           string  `json:"float_sum_bits"`
	LargeIntegerSumExact   string  `json:"large_integer_sum_exact"`
	Binary64Collapses      bool    `json:"binary64_collapses_adjacent_integers"`
	MinorUnits             int     `json:"minor_units"`
}

func inspect(text string) report {
	a, b := float64(0.1), float64(0.2)
	sum := a + b
	largeInteger := int64(1 << 53)
	var bigEndian, littleEndian [4]byte
	binary.BigEndian.PutUint32(bigEndian[:], 0x01020304)
	binary.LittleEndian.PutUint32(littleEndian[:], 0x01020304)
	negativeThirteenValue := int8(-13)
	negativeThirteen := []byte{byte(negativeThirteenValue)}
	negativeTwentyFiveValue := int8(-25)
	negativeTwentyFive := []byte{byte(negativeTwentyFiveValue)}
	return report{
		UTF8Bytes:              len(text),
		UTF8Hex:                fmt.Sprintf("%X", []byte(text)),
		Uint32BigEndianHex:     fmt.Sprintf("%X", bigEndian),
		Uint32LittleEndianHex:  fmt.Sprintf("%X", littleEndian),
		Uint8ThirteenBinary:    fmt.Sprintf("%08b", uint8(13)),
		Int8NegativeThirteen:   fmt.Sprintf("%02X", negativeThirteen),
		Uint8TwentyFiveBinary:  fmt.Sprintf("%08b", uint8(25)),
		Int8NegativeTwentyFive: fmt.Sprintf("%02X", negativeTwentyFive),
		CodePoints:             utf8.RuneCountInString(text),
		NativeLength:           len(text),
		FloatSum:               sum,
		FloatSumBits:           fmt.Sprintf("%016X", math.Float64bits(sum)),
		LargeIntegerSumExact:   fmt.Sprint(largeInteger + 1),
		Binary64Collapses:      float64(largeInteger) == float64(largeInteger+1),
		MinorUnits:             10 + 20,
	}
}

func main() {
	text := "中😀"
	if len(os.Args) > 1 {
		data, err := os.ReadFile(os.Args[1])
		if err != nil {
			fmt.Fprintln(os.Stderr, err)
			os.Exit(1)
		}
		text = strings.TrimSpace(string(data))
	}
	encoder := json.NewEncoder(os.Stdout)
	encoder.SetIndent("", "  ")
	if err := encoder.Encode(inspect(text)); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}
