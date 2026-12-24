#!/usr/bin/env bash
# 事业单位计算机专技岗（Java方向）题库考试系统 - 一键编译运行
# 需要 JDK 8+
cd "$(dirname "$0")"
mkdir -p out
javac -encoding UTF-8 -d out Question.java QuestionBankLoader.java RecordStore.java ExamApp.java || exit 1
java -Dfile.encoding=UTF-8 -cp out ExamApp "$@"
