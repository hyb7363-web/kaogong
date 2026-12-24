import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 解析 Markdown 题库：题目行、选项行、考察方向、参考答案、衍生提问 五类标记 */
public class QuestionBankLoader {
    private static final Pattern HEAD = Pattern.compile("^###\\s*【题目(\\d+)】\\s*(.*)$");
    private static final Pattern OPT = Pattern.compile("^([A-H])[.、．]\\s*\\S.*$");
    private static final Pattern CORRECT = Pattern.compile("\\*\\*([A-H])\\*\\*");

    public static List<Question> load(File[] files) throws IOException {
        List<Question> list = new ArrayList<Question>();
        for (File f : files) parse(f, list);
        return list;
    }

    private static void parse(File f, List<Question> out) throws IOException {
        String chapter = "未分组";
        Question q = null;
        boolean inAnswer = false;
        for (String raw : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.startsWith("## ") && !line.startsWith("###")) {
                if (q != null) { out.add(finish(q)); q = null; }
                inAnswer = false;
                chapter = line.substring(3).trim();
                continue;
            }
            Matcher h = HEAD.matcher(line);
            if (h.matches()) {
                if (q != null) out.add(finish(q));
                q = new Question();
                q.id = Integer.parseInt(h.group(1));
                q.text = h.group(2).trim();
                q.chapter = chapter;
                inAnswer = false;
                continue;
            }
            if (q == null) continue;
            if (line.startsWith("**考察方向")) { q.direction = stripField(line); inAnswer = false; continue; }
            if (line.startsWith("**参考答案"))   { q.answer   = stripField(line); inAnswer = true;  continue; }
            if (line.startsWith("**衍生提问"))   { q.derivative = stripField(line); inAnswer = false; continue; }
            if (line.startsWith("```")) continue; // 代码围栏行不展示
            if (OPT.matcher(line).matches() && !inAnswer && q.answer.length() == 0) {
                q.options.add(line);
                continue;
            }
            if (inAnswer) {
                if (line.length() > 0) q.answer = q.answer.length() == 0 ? line : q.answer + "\n" + line;
            } else if (line.length() > 0) {
                q.text = q.text + "\n" + line; // 题干续行（如代码片段）
            }
        }
        if (q != null) out.add(finish(q));
    }

    private static Question finish(Question q) {
        if (!q.options.isEmpty()) {
            Matcher m = CORRECT.matcher(q.answer);
            if (m.find()) {
                int idx = m.group(1).charAt(0) - 'A';
                if (idx < q.options.size()) q.correctIndex = idx;
            }
        }
        return q;
    }

    /** "**考察方向：** 笔试" -> "笔试" */
    private static String stripField(String line) {
        int i = line.indexOf("**", 2);
        return i < 0 ? line : line.substring(i + 2).trim();
    }

    /**
     * 自动定位题库文件：
     * 1) 显式路径参数；2) ./chapters 目录；3) 当前目录与上级目录中包含题目标记的 .md 文件
     */
    public static File[] resolveBank(String explicit) {
        if (explicit != null) {
            File p = new File(explicit);
            if (p.isDirectory()) {
                File[] fs = p.listFiles(new java.io.FilenameFilter() {
                    public boolean accept(File d, String n) { return n.toLowerCase().endsWith(".md"); }
                });
                if (fs != null) { Arrays.sort(fs, byName()); return fs; }
            }
            return new File[]{p};
        }
        File ch = new File("chapters");
        if (ch.isDirectory()) {
            File[] fs = ch.listFiles(new java.io.FilenameFilter() {
                public boolean accept(File d, String n) { return n.toLowerCase().endsWith(".md") && n.startsWith("ch"); }
            });
            if (fs != null && fs.length > 0) { Arrays.sort(fs, byName()); return fs; }
        }
        List<File> found = new ArrayList<File>();
        for (File dir : new File[]{new File("."), new File("..")}) {
            File[] fs = dir.listFiles();
            if (fs == null) continue;
            Arrays.sort(fs, byName());
            for (File f : fs) {
                if (f.getName().toLowerCase().endsWith(".md") && hasQuestions(f)) found.add(f);
            }
            if (!found.isEmpty()) break; // 优先当前目录，找不到再向上
        }
        return found.toArray(new File[0]);
    }

    private static Comparator<File> byName() {
        return new Comparator<File>() {
            public int compare(File a, File b) { return a.getName().compareTo(b.getName()); }
        };
    }

    private static boolean hasQuestions(File f) {
        try {
            String head = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            return head.contains("### 【题目");
        } catch (IOException e) {
            return false;
        }
    }
}
