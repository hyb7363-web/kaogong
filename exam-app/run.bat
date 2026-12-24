@echo off
rem 事业单位计算机专技岗（Java方向）题库考试系统 - 一键编译运行
rem 需要 JDK 8 及以上，并将 javac/java 加入 PATH
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out Question.java QuestionBankLoader.java RecordStore.java ExamApp.java
if errorlevel 1 (
  echo [ERROR] Compile failed. Please install JDK 8+ and put javac/java in PATH.
  pause
  exit /b 1
)
java -Dfile.encoding=UTF-8 -cp out ExamApp
if errorlevel 1 pause
