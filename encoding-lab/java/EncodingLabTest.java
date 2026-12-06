public final class EncodingLabTest {
    public static void main(String[] args) {
        EncodingLab.Report text = EncodingLab.inspect("中😀");
        require(text.utf8Bytes() == 7, "UTF-8 byte length");
        require(text.utf8Hex().equals("E4B8ADF09F9880"), "UTF-8 byte values");
        require(text.uint32BigEndianHex().equals("01020304"), "big-endian integer bytes");
        require(text.uint32LittleEndianHex().equals("04030201"), "little-endian integer bytes");
        require(text.uint8ThirteenBinary().equals("00001101"), "8-bit unsigned integer bits");
        require(text.int8NegativeThirteenHex().equals("F3"), "8-bit signed two's-complement bytes");
        require(text.uint8TwentyFiveBinary().equals("00011001"), "second 8-bit unsigned integer bits");
        require(text.int8NegativeTwentyFiveHex().equals("E7"), "second 8-bit signed two's-complement bytes");
        require(text.codePoints() == 2, "Unicode code point count");
        require(text.nativeLength() == 3, "Java UTF-16 code unit count");

        EncodingLab.Report numbers = EncodingLab.inspect("ticket");
        require(numbers.floatSum() != 0.3, "binary floating-point representation");
        require(numbers.floatSumBits().equals("3FD3333333333334"), "IEEE 754 binary64 bit pattern");
        require(numbers.largeIntegerSumExact().equals("9007199254740993"), "exact 64-bit integer arithmetic");
        require(numbers.binary64CollapsesAdjacentIntegers(), "binary64 adjacent integer precision boundary");
        require(numbers.minorUnits() == 30, "integer minor units");
        require(EncodingLab.inspect("e\u0301").codePoints() == 2, "combining sequence code points");
        require(EncodingLab.inspect("é").codePoints() == 1, "precomposed code point");
        require(EncodingLab.inspect("e\u0301").utf8Bytes() == 3, "combining sequence bytes");
        require(!"e\u0301".equals("é"), "no implicit Unicode normalization");
        String id = "9007199254740993";
        require(Long.parseLong(id) == 9007199254740993L, "exact long parsing");
        require((long) Double.parseDouble(id) == 9007199254740992L, "double parsing loses ID precision");
        require(Long.toString(Long.parseLong(id)).equals(id), "exact string-long round trip");
        System.out.println("PASS 22 encoding and number checks");
    }

    private static void require(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}
