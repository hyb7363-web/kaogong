import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

/** 学习记录持久化：错题本、最佳成绩（records.properties） */
public class RecordStore {
    private final File file = new File("records.properties");
    private final Properties props = new Properties();
    private final Set<Integer> wrong = new LinkedHashSet<Integer>();
    private int bestScore = 0;

    public RecordStore() {
        if (file.exists()) {
            FileInputStream in = null;
            try {
                in = new FileInputStream(file);
                props.load(in);
                for (String s : props.getProperty("wrong", "").split(",")) {
                    try { wrong.add(Integer.valueOf(s.trim())); } catch (NumberFormatException ignore) {}
                }
                try { bestScore = Integer.parseInt(props.getProperty("best", "0")); } catch (NumberFormatException ignore) {}
            } catch (IOException ignore) {
            } finally {
                if (in != null) try { in.close(); } catch (IOException ignore) {}
            }
        }
    }

    public synchronized void save() {
        StringBuilder sb = new StringBuilder();
        for (Integer id : wrong) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        props.setProperty("wrong", sb.toString());
        props.setProperty("best", String.valueOf(bestScore));
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            props.store(out, "kaogong exam records");
        } catch (IOException ignore) {
        } finally {
            if (out != null) try { out.close(); } catch (IOException ignore) {}
        }
    }

    public boolean isWrong(int id) { return wrong.contains(id); }

    public void addWrong(int id) {
        if (wrong.add(id)) save();
    }

    public void removeWrong(int id) {
        if (wrong.remove(id)) save();
    }

    public Set<Integer> wrongIds() { return new LinkedHashSet<Integer>(wrong); }

    public int wrongCount() { return wrong.size(); }

    public void clearWrong() { wrong.clear(); save(); }

    public int getBestScore() { return bestScore; }

    public void updateBest(int score) {
        if (score > bestScore) { bestScore = score; save(); }
    }
}
