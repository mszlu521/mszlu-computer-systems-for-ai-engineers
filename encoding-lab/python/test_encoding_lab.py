import json
import unittest

from encoding_lab import inspect


class EncodingLabTests(unittest.TestCase):
    def test_utf8_bytes_code_points_and_native_length_are_distinct(self):
        result = inspect("中😀")
        self.assertEqual(result["utf8_bytes"], 7)
        self.assertEqual(result["utf8_hex"], "E4B8ADF09F9880")
        self.assertEqual(result["uint32_big_endian_hex"], "01020304")
        self.assertEqual(result["uint32_little_endian_hex"], "04030201")
        self.assertEqual(result["uint8_13_binary"], "00001101")
        self.assertEqual(result["int8_negative_13_hex"], "F3")
        self.assertEqual(result["uint8_25_binary"], "00011001")
        self.assertEqual(result["int8_negative_25_hex"], "E7")
        self.assertEqual(result["code_points"], 2)
        self.assertEqual(result["native_length"], 2)

    def test_float_and_integer_minor_unit_examples(self):
        result = inspect("ticket")
        self.assertNotEqual(result["float_sum"], 0.3)
        self.assertEqual(result["float_sum_bits"], "3FD3333333333334")
        self.assertEqual(result["large_integer_sum_exact"], "9007199254740993")
        self.assertTrue(result["binary64_collapses_adjacent_integers"])
        self.assertEqual(result["minor_units"], 30)

    def test_visible_glyph_is_not_the_code_point_contract(self):
        self.assertEqual(inspect("e\u0301")["code_points"], 2)
        self.assertEqual(inspect("é")["code_points"], 1)
        self.assertEqual(inspect("e\u0301")["utf8_bytes"], 3)
        self.assertNotEqual("e\u0301", "é")

    def test_json_decoder_type_decides_large_id_precision(self):
        number = json.loads('{"id":9007199254740993}')["id"]
        text = json.loads('{"id":"9007199254740993"}')["id"]
        self.assertIs(type(number), int)
        self.assertEqual(number, 9007199254740993)
        self.assertEqual(text, "9007199254740993")
        self.assertEqual(int(text), number)
        self.assertEqual(float(number), 9007199254740992)


if __name__ == "__main__":
    unittest.main()
