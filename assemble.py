# -*- coding: utf-8 -*-
"""合并分章题库为完整文档，并校验题目数量与字段完整性。"""
import re
import io
import os
import sys

BASE = os.path.dirname(os.path.abspath(__file__))
CHAPTERS = ["ch01", "ch02", "ch03", "ch04", "ch05", "ch06", "ch07"]
EXPECTED = {"ch01": 70, "ch02": 80, "ch03": 60, "ch04": 50, "ch05": 40, "ch06": 30, "ch07": 20}
OUT_NAME = "事业单位计算机专技岗（Java方向）面试笔试全套题库.md"

def read(path):
    with io.open(path, "r", encoding="utf-8") as f:
        return f.read()

report = []
parts = [read(os.path.join(BASE, "chapters", "00-header.md"))]
total = 0
for ch in CHAPTERS:
    text = read(os.path.join(BASE, "chapters", ch + ".md"))
    ids = re.findall(r"^###\s*【题目(\d+)】", text, re.M)
    n = len(ids)
    total += n
    ok = "OK" if n == EXPECTED[ch] else "!!! 期望 " + str(EXPECTED[ch])
    dup = len(ids) - len(set(ids))
    seq = "OK" if dup == 0 else "有重复"
    missing_dir = text.count("**考察方向") - n
    missing_ans = text.count("**参考答案") - n
    missing_dev = text.count("**衍生提问") - n
    fields = "字段齐全" if (missing_dir == 0 and missing_ans == 0 and missing_dev == 0) else (
        "缺字段 考察方向:%d 参考答案:%d 衍生提问:%d" % (-missing_dir, -missing_ans, -missing_dev))
    report.append("%s: %3d 题 [%s] [编号%s] [%s] 首题=%s 末题=%s" % (ch, n, ok, seq, fields, ids[0] if ids else "-", ids[-1] if ids else "-"))
    parts.append(text)

merged = "\n".join(p.rstrip() + "\n" for p in parts)
with io.open(os.path.join(BASE, OUT_NAME), "w", encoding="utf-8") as f:
    f.write(merged)

report.append("合计: %d 题 (要求 >= 350)" % total)
report.append("输出: " + OUT_NAME)
report.append("输出题数: %d" % len(re.findall(r"^###\s*【题目(\d+)】", merged, re.M)))

# 选择题（含A.选项行）统计
mc = 0
for ch in CHAPTERS:
    text = read(os.path.join(BASE, "chapters", ch + ".md"))
    blocks = re.split(r"^###\s*【题目", text, flags=re.M)[1:]
    for b in blocks:
        if re.search(r"^A[.、．]", b, re.M):
            mc += 1
report.append("选择题(带选项)总数: %d  简答/面试题总数: %d" % (mc, total - mc))

with io.open(os.path.join(BASE, "_count.txt"), "w", encoding="utf-8") as f:
    f.write("\n".join(report) + "\n")
print("DONE")
