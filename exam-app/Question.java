import java.util.ArrayList;
import java.util.List;

/** 题目模型：由 Markdown 题库解析而来 */
public class Question {
    public int id;
    public String chapter = "";
    public String text = "";
    public List<String> options = new ArrayList<String>();
    public String direction = "";
    public String answer = "";
    public String derivative = "";
    /** >=0 表示选择题的正确选项下标；-1 表示简答/面试题 */
    public int correctIndex = -1;

    public boolean isMC() {
        return correctIndex >= 0;
    }

    /** 纯文本显示（去掉 Markdown 加粗符号） */
    public static String plain(String s) {
        if (s == null) return "";
        return s.replace("**", "").replace("`", "");
    }

    public String shortText() {
        String t = plain(text).replaceAll("\\s+", " ").trim();
        return t.length() > 60 ? t.substring(0, 60) + "…" : t;
    }
}
