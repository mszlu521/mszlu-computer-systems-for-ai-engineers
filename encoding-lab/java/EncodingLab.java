import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;

public final class EncodingLab {
    public record Report(int utf8Bytes, String utf8Hex, String uint32BigEndianHex,
                         String uint32LittleEndianHex, String uint8ThirteenBinary,
                         String int8NegativeThirteenHex, String uint8TwentyFiveBinary,
                         String int8NegativeTwentyFiveHex, int codePoints, int nativeLength,
                         double floatSum, String floatSumBits, String largeIntegerSumExact,
                         boolean binary64CollapsesAdjacentIntegers, int minorUnits) {}

    private static String uint32Hex(ByteOrder order) {
        byte[] bytes = ByteBuffer.allocate(Integer.BYTES)
                .order(order)
                .putInt(0x01020304)
                .array();
        return HexFormat.of().withUpperCase().formatHex(bytes);
    }

    public static Report inspect(String text) {
        double floatSum = 0.1 + 0.2;
        long largeInteger = 1L << 53;
        return new Report(
                text.getBytes(StandardCharsets.UTF_8).length,
                HexFormat.of().withUpperCase().formatHex(text.getBytes(StandardCharsets.UTF_8)),
                uint32Hex(ByteOrder.BIG_ENDIAN),
                uint32Hex(ByteOrder.LITTLE_ENDIAN),
                String.format("%8s", Integer.toBinaryString(13)).replace(' ', '0'),
                HexFormat.of().withUpperCase().formatHex(new byte[] {(byte) -13}),
                String.format("%8s", Integer.toBinaryString(25)).replace(' ', '0'),
                HexFormat.of().withUpperCase().formatHex(new byte[] {(byte) -25}),
                text.codePointCount(0, text.length()),
                text.length(),
                floatSum,
                String.format("%016X", Double.doubleToRawLongBits(floatSum)),
                Long.toString(largeInteger + 1),
                (double) largeInteger == (double) (largeInteger + 1),
                10 + 20);
    }

    public static void main(String[] args) throws Exception {
        String text = args.length == 0 ? "中😀" : Files.readString(Path.of(args[0]), StandardCharsets.UTF_8).strip();
        Report report = inspect(text);
        System.out.printf("utf8_bytes=%d utf8_hex=%s uint32_big_endian_hex=%s uint32_little_endian_hex=%s uint8_13_binary=%s int8_negative_13_hex=%s uint8_25_binary=%s int8_negative_25_hex=%s code_points=%d native_length=%d float_sum=%.17g float_sum_bits=%s large_integer_sum_exact=%s binary64_collapses_adjacent_integers=%s minor_units=%d%n",
                report.utf8Bytes(), report.utf8Hex(), report.uint32BigEndianHex(), report.uint32LittleEndianHex(),
                report.uint8ThirteenBinary(), report.int8NegativeThirteenHex(),
                report.uint8TwentyFiveBinary(), report.int8NegativeTwentyFiveHex(),
                report.codePoints(), report.nativeLength(),
                report.floatSum(), report.floatSumBits(), report.largeIntegerSumExact(),
                report.binary64CollapsesAdjacentIntegers(), report.minorUnits());
    }
}
