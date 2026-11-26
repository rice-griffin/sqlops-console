import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from slowlog_report import fingerprint, parse, summarize, to_markdown

SAMPLE = """# Time: 2026-11-20T10:15:03.123456Z
# User@Host: sqlops[sqlops] @ localhost []  Id:    42
# Query_time: 2.345678  Lock_time: 0.000123 Rows_sent: 1  Rows_examined: 1200000
SET timestamp=1732097703;
SELECT * FROM t_order WHERE user_id = 1001;
# Time: 2026-11-20T10:16:11.000000Z
# User@Host: sqlops[sqlops] @ localhost []  Id:    43
# Query_time: 1.100000  Lock_time: 0.000100 Rows_sent: 1  Rows_examined: 900000
SET timestamp=1732097771;
SELECT * FROM t_order WHERE user_id = 2002;
# Time: 2026-11-20T10:17:01.000000Z
# Query_time: 0.500000  Lock_time: 0.000010 Rows_sent: 3  Rows_examined: 300
SELECT * FROM t_goods WHERE goods_name = 'coffee';
"""


class SlowLogReportTest(unittest.TestCase):
    def test_fingerprint(self):
        self.assertEqual(
            "SELECT * FROM T_ORDER WHERE USER_ID = ?;",
            fingerprint("select * from t_order where user_id = 1001;"),
        )
        self.assertEqual(
            "SELECT * FROM T_GOODS WHERE GOODS_NAME = ?",
            fingerprint("SELECT * FROM t_goods WHERE goods_name = 'coffee'"),
        )

    def test_parse(self):
        records = parse(SAMPLE)
        self.assertEqual(3, len(records))
        self.assertEqual("sqlops[sqlops]", records[0]["user"])
        self.assertAlmostEqual(2.345678, records[0]["query_time"])
        self.assertEqual(1200000, records[0]["rows_examined"])
        self.assertEqual(records[0]["fingerprint"], records[1]["fingerprint"])
        self.assertEqual([], parse(""))

    def test_summarize(self):
        stats = summarize(parse(SAMPLE), 10)
        self.assertEqual(2, len(stats))
        self.assertEqual(2, stats[0]["count"])
        self.assertAlmostEqual(3445.678, stats[0]["total_ms"], places=3)
        self.assertEqual(1200000, stats[0]["max_rows_examined"])
        self.assertEqual([], summarize(parse(SAMPLE), 0))

    def test_markdown(self):
        text = to_markdown(summarize(parse(SAMPLE), 10))
        self.assertIn("# 慢查询 TopN", text)
        self.assertIn("T_ORDER", text)
        self.assertTrue(text.startswith("# 慢查询 TopN"))


if __name__ == "__main__":
    unittest.main()
