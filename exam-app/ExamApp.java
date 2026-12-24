import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

/**
 * 事业单位计算机专技岗（Java方向）题库考试系统
 * 功能：顺序/章节刷题（即时判分+解析）、限时模拟考试（答题卡+自动评分）、错题本。
 * 数据：直接解析《事业单位计算机专技岗（Java方向）面试笔试全套题库.md》。
 */
public class ExamApp extends JFrame {

    // ---------- 配色 ----------
    static final Color PRIMARY = new Color(0x2563EB);
    static final Color PRIMARY_DK = new Color(0x1D4ED8);
    static final Color PRIMARY_LT = new Color(0xEAF1FF);
    static final Color BG = new Color(0xF3F5F9);
    static final Color TEXT = new Color(0x1F2937);
    static final Color SUBTLE = new Color(0x6B7280);
    static final Color BORDER = new Color(0xE2E8F0);
    static final Color GREEN = new Color(0x16A34A);
    static final Color GREEN_LT = new Color(0xECFDF5);
    static final Color RED = new Color(0xDC2626);
    static final Color RED_LT = new Color(0xFEF2F2);
    static final Color ORANGE = new Color(0xD97706);
    static final Color ORANGE_LT = new Color(0xFFFBEB);
    static final Color PURPLE = new Color(0x7C3AED);
    static final Color PURPLE_LT = new Color(0xF3E8FF);

    static List<Question> BANK = new ArrayList<Question>();
    static RecordStore STORE;

    // 练习状态
    List<Question> practiceList;
    int practiceIdx;
    boolean wrongReview;
    final Map<Integer, Integer> chosen = new HashMap<Integer, Integer>(); // 题号->所选选项

    // 模考状态
    List<Question> examList;
    int examIdx;
    final Map<Integer, Integer> examChosen = new HashMap<Integer, Integer>();
    int remainSeconds;
    Timer examTimer;
    JLabel timerLabel;

    JPanel screenHost;

    public static void main(String[] args) throws Exception {
        String explicit = null;
        for (String a : args) if (!a.startsWith("--")) explicit = a;
        List<Question> bank = QuestionBankLoader.load(QuestionBankLoader.resolveBank(explicit));
        if (bank.isEmpty()) {
            JOptionPane.showMessageDialog(null, "未找到题库文件（*.md 中需包含 “### 【题目” 标记）。\n请把题库放在程序目录或 chapters/ 目录下。",
                    "考试系统", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (args.length > 0 && args[0].equals("--check")) {
            check(bank);
            return;
        }
        BANK = bank;
        STORE = new RecordStore();
        SwingUtilities.invokeLater(new Runnable() {
            public void run() { new ExamApp().setVisible(true); }
        });
    }

    static void check(List<Question> bank) {
        LinkedHashMap<String, int[]> by = new LinkedHashMap<String, int[]>();
        int mc = 0;
        for (Question q : bank) {
            int[] v = by.get(q.chapter);
            if (v == null) { v = new int[2]; by.put(q.chapter, v); }
            v[0]++;
            if (q.isMC()) { v[1]++; mc++; }
        }
        System.out.println("TOTAL=" + bank.size() + " MC=" + mc + " SUBJECTIVE=" + (bank.size() - mc));
        for (Map.Entry<String, int[]> e : by.entrySet()) {
            System.out.println("CHAPTER | " + e.getKey() + " | " + e.getValue()[0] + " | 选择题 " + e.getValue()[1]);
        }
        System.out.println("CHECK_OK");
    }

    public ExamApp() {
        setTitle("事业单位计算机专技岗（Java方向）· 题库考试系统");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(1100, 760);
        setMinimumSize(new Dimension(960, 640));
        setLocationRelativeTo(null);
        try { UiSetup.setup(); } catch (Throwable ignore) {}
        screenHost = new JPanel(new BorderLayout());
        screenHost.setBackground(BG);
        setContentPane(screenHost);
        showHome();
    }

    // ==================== 首页 ====================

    void showHome() {
        stopExamTimer();
        JPanel home = new JPanel(new BorderLayout());
        home.setBackground(BG);

        JPanel banner = header("题库考试系统", "事业单位计算机专技岗（Java方向）· 笔试 + 面试一站式刷题", null);
        home.add(banner, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setBorder(new EmptyBorder(24, 56, 16, 56));

        int mc = 0;
        for (Question q : BANK) if (q.isMC()) mc++;

        JPanel stats = new JPanel(new GridLayout(1, 4, 16, 0));
        stats.setOpaque(false);
        stats.add(statCard(String.valueOf(BANK.size()), "题库总量", PRIMARY));
        stats.add(statCard(String.valueOf(mc), "选择题（可模考）", PURPLE));
        stats.add(statCard(String.valueOf(STORE.wrongCount()), "错题本", RED));
        stats.add(statCard(String.valueOf(STORE.getBestScore()), "模考最佳成绩", GREEN));
        stats.setAlignmentX(Component.CENTER_ALIGNMENT);
        center.add(stats);
        center.add(Box.createVerticalStrut(26));

        JPanel menu = new JPanel(new GridLayout(2, 2, 16, 16));
        menu.setOpaque(false);
        menu.add(menuBtn("顺序刷题", "全部 " + BANK.size() + " 题 · 即时判分 · 看解析", PRIMARY, PRIMARY_DK,
                new Runnable() { public void run() { startPractice("顺序刷题", BANK, false); } }));
        menu.add(menuBtn("章节练习", "七大章节专项突破", PURPLE, new Color(0x6D28D9),
                new Runnable() { public void run() { pickChapter(); } }));
        menu.add(menuBtn("模拟考试", "随机抽题 · 限时作答 · 自动评分", ORANGE, new Color(0xB45309),
                new Runnable() { public void run() { pickExamCount(); } }));
        menu.add(menuBtn("错题本", "共 " + STORE.wrongCount() + " 题待攻克 · 答对自动移出", RED, new Color(0xB91C1C),
                new Runnable() { public void run() { openWrongBook(); } }));
        menu.setAlignmentX(Component.CENTER_ALIGNMENT);
        center.add(menu);
        center.add(Box.createVerticalStrut(16));

        JLabel tip = new JLabel("小贴士：先顺序刷题标记错题 → 错题本二刷 → 考前用模拟考试检验；选择题自动判分，简答题对照参考答案自评。",
                SwingConstants.CENTER);
        tip.setFont(font(Font.PLAIN, 13));
        tip.setForeground(SUBTLE);
        tip.setAlignmentX(Component.CENTER_ALIGNMENT);
        center.add(tip);

        home.add(center, BorderLayout.CENTER);
        JLabel foot = new JLabel("数据源：事业单位计算机专技岗（Java方向）面试笔试全套题库.md", SwingConstants.CENTER);
        foot.setFont(font(Font.PLAIN, 12));
        foot.setForeground(SUBTLE);
        foot.setBorder(new EmptyBorder(8, 0, 14, 0));
        home.add(foot, BorderLayout.SOUTH);

        switchScreen(home);
    }

    void pickChapter() {
        LinkedHashMap<String, List<Question>> by = new LinkedHashMap<String, List<Question>>();
        for (Question q : BANK) {
            List<Question> l = by.get(q.chapter);
            if (l == null) { l = new ArrayList<Question>(); by.put(q.chapter, l); }
            l.add(q);
        }
        JComboBox<String> box = new JComboBox<String>();
        for (Map.Entry<String, List<Question>> e : by.entrySet()) {
            box.addItem(e.getKey() + "（" + e.getValue().size() + "题）");
        }
        int r = JOptionPane.showConfirmDialog(this, new Object[]{"请选择章节：", box}, "章节练习",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        int i = box.getSelectedIndex();
        int k = 0;
        for (Map.Entry<String, List<Question>> e : by.entrySet()) {
            if (k++ == i) { startPractice(e.getKey(), e.getValue(), false); return; }
        }
    }

    void pickExamCount() {
        List<Question> mc = new ArrayList<Question>();
        for (Question q : BANK) if (q.isMC()) mc.add(q);
        if (mc.size() < 10) { toast("选择题数量不足，无法模考"); return; }
        JComboBox<String> box = new JComboBox<String>(new String[]{
                "20 题 / 20 分钟", "40 题 / 40 分钟", "60 题 / 60 分钟", "全部选择题（" + mc.size() + "题）"});
        int r = JOptionPane.showConfirmDialog(this, new Object[]{"选择题量与考试时长：", box}, "模拟考试",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        int n;
        int sel = box.getSelectedIndex();
        if (sel == 0) n = 20; else if (sel == 1) n = 40; else if (sel == 2) n = 60; else n = mc.size();
        if (n > mc.size()) n = mc.size();
        Collections.shuffle(mc, new java.util.Random(System.currentTimeMillis()));
        examList = new ArrayList<Question>(mc.subList(0, n));
        examChosen.clear();
        examIdx = 0;
        remainSeconds = n * 60;
        showExam();
    }

    // ==================== 刷题 ====================

    void startPractice(String title, List<Question> list, boolean wrongReviewMode) {
        stopExamTimer();
        if (list == null || list.isEmpty()) { toast("没有可练习的题目"); return; }
        practiceList = list;
        practiceIdx = 0;
        wrongReview = wrongReviewMode;
        chosen.clear();
        renderPractice(title);
    }

    void renderPractice(String title) {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(BG);
        page.add(header(title, practiceInfo(), backBtn()), BorderLayout.NORTH);
        page.add(practiceCenter(), BorderLayout.CENTER);
        switchScreen(page);
    }

    String practiceInfo() {
        return "第 " + (practiceIdx + 1) + " / " + practiceList.size() + " 题 · " + practiceList.get(practiceIdx).chapter
                + (wrongReview ? " · 答对自动移出错题本" : "");
    }

    JComponent practiceCenter() {
        final Question q = practiceList.get(practiceIdx);
        Integer pick = chosen.get(q.id);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(BG);
        wrap.setBorder(new EmptyBorder(18, 40, 12, 40));

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Color.WHITE);
        card.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(18, 22, 18, 22)));

        card.add(chips(q));
        card.add(Box.createVerticalStrut(10));

        JTextArea qt = textArea(Question.plain(q.text), font(Font.BOLD, 16), TEXT);
        card.add(qt);
        card.add(Box.createVerticalStrut(14));

        if (q.isMC()) {
            JPanel opts = new JPanel();
            opts.setLayout(new BoxLayout(opts, BoxLayout.Y_AXIS));
            opts.setOpaque(false);
            opts.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (int i = 0; i < q.options.size(); i++) {
                final int idx = i;
                OptionRow row = new OptionRow(letter(i), q.options.get(i));
                if (pick == null) {
                    row.onClick(new Runnable() {
                        public void run() { answerPracticeMC(q, idx); }
                    });
                } else {
                    if (idx == q.correctIndex) row.setState(OptionRow.RIGHT);
                    else if (idx == pick.intValue()) row.setState(OptionRow.WRONG);
                    else row.setState(OptionRow.DIM);
                    row.setCursor(Cursor.getDefaultCursor());
                }
                opts.add(row);
                opts.add(Box.createVerticalStrut(8));
            }
            card.add(opts);
            if (pick != null) {
                card.add(Box.createVerticalStrut(12));
                card.add(explainPanel(q, pick.intValue() == q.correctIndex));
            }
        } else {
            boolean revealed = chosen.containsKey(-q.id);
            if (!revealed) {
                JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
                p.setOpaque(false);
                p.add(ghostBtn("显示参考答案", new Runnable() {
                    public void run() { chosen.put(-q.id, 0); renderPractice(currentTitle()); }
                }));
                card.add(p);
            } else {
                card.add(explainPanel(q, true));
                card.add(Box.createVerticalStrut(10));
                JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
                p.setOpaque(false);
                p.add(softBtn("已掌握", GREEN, GREEN_LT, new Runnable() {
                    public void run() { STORE.removeWrong(q.id); toast("已从错题本移除"); renderPractice(currentTitle()); }
                }));
                p.add(softBtn("记错了，加入错题本", RED, RED_LT, new Runnable() {
                    public void run() { STORE.addWrong(q.id); toast("已加入错题本"); renderPractice(currentTitle()); }
                }));
                card.add(p);
            }
        }

        wrap.add(card, BorderLayout.NORTH);

        JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 12, 12));
        south.setBackground(BG);
        south.add(ghostBtn("← 上一题", new Runnable() {
            public void run() { if (practiceIdx > 0) { practiceIdx--; renderPractice(currentTitle()); } }
        }));
        south.add(primaryBtn("下一题 →", new Runnable() {
            public void run() { nextPractice(); }
        }));
        south.add(ghostBtn("返回首页", new Runnable() { public void run() { showHome(); } }));
        wrap.add(south, BorderLayout.SOUTH);

        JScrollPane sp = new JScrollPane(wrap);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.getViewport().setBackground(BG);
        return sp;
    }

    String currentTitle() {
        return wrongReview ? "错题本复习" : (practiceList.size() == BANK.size() ? "顺序刷题" : "章节练习");
    }

    void answerPracticeMC(Question q, int idx) {
        chosen.put(q.id, idx);
        boolean right = idx == q.correctIndex;
        if (!right) {
            STORE.addWrong(q.id);
            toast("答错了，已加入错题本");
        } else if (wrongReview) {
            STORE.removeWrong(q.id);
            toast("答对了，已移出错题本");
        }
        renderPractice(currentTitle());
    }

    void nextPractice() {
        if (practiceIdx < practiceList.size() - 1) {
            practiceIdx++;
            renderPractice(currentTitle());
        } else {
            int done = 0;
            for (Question q : practiceList) if (q.isMC() && chosen.containsKey(q.id)) done++;
            JOptionPane.showMessageDialog(this, "已经是最后一题！\n本题组共 " + practiceList.size() + " 题，选择题已作答 " + done
                    + " 题。\n建议进入错题本复习或开始模拟考试。", "刷题完成", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    // ==================== 模拟考试 ====================

    void showExam() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(BG);
        timerLabel = new JLabel(formatTime(remainSeconds), SwingConstants.CENTER);
        timerLabel.setFont(font(Font.BOLD, 18));
        timerLabel.setForeground(Color.WHITE);
        timerLabel.setBorder(new EmptyBorder(4, 14, 4, 14));
        page.add(header("模拟考试", "共 " + examList.size() + " 题 · 答题卡可跳转 · 到时自动交卷", timerLabel), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(BG);
        center.add(examCenter(), BorderLayout.CENTER);
        center.add(palettePanel(), BorderLayout.EAST);
        page.add(center, BorderLayout.CENTER);

        startExamTimer();
        switchScreen(page);
    }

    void startExamTimer() {
        stopExamTimer();
        examTimer = new Timer(1000, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { examTick(); }
        });
        examTimer.start();
    }

    void stopExamTimer() {
        if (examTimer != null) { examTimer.stop(); examTimer = null; }
    }

    void examTick() {
        remainSeconds--;
        if (timerLabel != null) {
            timerLabel.setText(formatTime(remainSeconds));
            timerLabel.setForeground(remainSeconds <= 60 ? new Color(0xFCA5A5) : Color.WHITE);
        }
        if (remainSeconds <= 0) {
            stopExamTimer();
            submitExam(true);
        }
    }

    JComponent examCenter() {
        final Question q = examList.get(examIdx);
        Integer pick = examChosen.get(q.id);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(BG);
        wrap.setBorder(new EmptyBorder(18, 36, 12, 20));

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Color.WHITE);
        card.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(18, 22, 18, 22)));

        card.add(chips(q));
        card.add(Box.createVerticalStrut(10));
        card.add(textArea(Question.plain(q.text), font(Font.BOLD, 16), TEXT));
        card.add(Box.createVerticalStrut(14));

        JPanel opts = new JPanel();
        opts.setLayout(new BoxLayout(opts, BoxLayout.Y_AXIS));
        opts.setOpaque(false);
        opts.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int i = 0; i < q.options.size(); i++) {
            final int idx = i;
            OptionRow row = new OptionRow(letter(i), q.options.get(i));
            if (pick != null && idx == pick.intValue()) row.setState(OptionRow.SELECTED);
            row.onClick(new Runnable() {
                public void run() {
                    examChosen.put(q.id, idx);
                    refreshPalette();
                    renderExam();
                }
            });
            opts.add(row);
            opts.add(Box.createVerticalStrut(8));
        }
        card.add(opts);
        if (q.derivative.length() > 0) {
            card.add(Box.createVerticalStrut(10));
            JLabel tip = new JLabel("提示：模考模式下不显示解析，交卷后可在成绩页查看错题回顾。");
            tip.setFont(font(Font.PLAIN, 12));
            tip.setForeground(SUBTLE);
            card.add(tip);
        }

        wrap.add(card, BorderLayout.NORTH);

        JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 12, 12));
        south.setBackground(BG);
        south.add(ghostBtn("← 上一题", new Runnable() {
            public void run() { if (examIdx > 0) { examIdx--; renderExam(); } }
        }));
        south.add(primaryBtn("下一题 →", new Runnable() {
            public void run() { if (examIdx < examList.size() - 1) { examIdx++; renderExam(); } }
        }));
        south.add(dangerBtn("交卷", new Runnable() { public void run() { submitExam(false); } }));
        wrap.add(south, BorderLayout.SOUTH);

        JScrollPane sp = new JScrollPane(wrap);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.getViewport().setBackground(BG);
        return sp;
    }

    void renderExam() {
        // 保留头部与答题卡，仅重建中央题目区
        Component c = screenHost.getComponentCount() > 0 ? screenHost.getComponent(0) : null;
        if (!(c instanceof JPanel)) { showExam(); return; }
        JPanel page = (JPanel) c;
        BorderLayout lay = (BorderLayout) page.getLayout();
        Component oldCenter = lay.getLayoutComponent(BorderLayout.CENTER);
        page.remove(oldCenter);
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(BG);
        center.add(examCenter(), BorderLayout.CENTER);
        center.add(palettePanel(), BorderLayout.EAST);
        page.add(center, BorderLayout.CENTER);
        screenHost.revalidate();
        screenHost.repaint();
    }

    JComponent palettePanel() {
        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Color.WHITE);
        right.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(14, 12, 14, 12)));
        right.setPreferredSize(new Dimension(190, 0));

        JLabel cap = new JLabel("答题卡");
        cap.setFont(font(Font.BOLD, 14));
        cap.setForeground(TEXT);
        cap.setBorder(new EmptyBorder(0, 4, 10, 0));
        right.add(cap, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(0, 5, 6, 6));
        grid.setOpaque(false);
        for (int i = 0; i < examList.size(); i++) {
            final int idx = i;
            Question q = examList.get(i);
            JButton b = new JButton(String.valueOf(idx + 1));
            b.setFont(font(Font.PLAIN, 12));
            b.setFocusPainted(false);
            b.setBorderPainted(false);
            b.setContentAreaFilled(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setOpaque(false);
            b.setBorder(new EmptyBorder(2, 0, 2, 0)) ;
            if (idx == examIdx) b.setForeground(new Color(0x1E3A8A));
            else b.setForeground(examChosen.containsKey(q.id) ? PRIMARY : SUBTLE);
            b.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) { examIdx = idx; renderExam(); }
            });
            grid.add(b);
        }
        JScrollPane sp = new JScrollPane(grid);
        sp.setBorder(null);
        right.add(sp, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new GridLayout(0, 1, 0, 6));
        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(10, 0, 0, 0));
        int answered = examChosen.size();
        JLabel info = new JLabel("已答 " + answered + " / " + examList.size());
        info.setFont(font(Font.PLAIN, 12));
        info.setForeground(SUBTLE);
        bottom.add(info);
        JButton submit = primaryBtn("交 卷", new Runnable() { public void run() { submitExam(false); } });
        bottom.add(submit);
        right.add(bottom, BorderLayout.SOUTH);
        refreshPaletteTag = grid;
        return right;
    }

    JPanel refreshPaletteTag; // 最近一次的答题卡网格，便于刷新

    void refreshPalette() {
        if (refreshPaletteTag == null) return;
        for (Component c : refreshPaletteTag.getComponents()) {
            if (c instanceof JButton) {
                JButton b = (JButton) c;
                int idx;
                try { idx = Integer.parseInt(b.getText()) - 1; } catch (NumberFormatException ex) { continue; }
                Question q = examList.get(idx);
                if (idx == examIdx) b.setForeground(new Color(0x1E3A8A));
                else b.setForeground(examChosen.containsKey(q.id) ? PRIMARY : SUBTLE);
                b.repaint();
            }
        }
    }

    void submitExam(boolean auto) {
        int unanswered = examList.size() - examChosen.size();
        if (!auto) {
            String msg = unanswered > 0 ? "还有 " + unanswered + " 题未作答，确定交卷吗？" : "确定交卷吗？";
            int r = JOptionPane.showConfirmDialog(this, msg, "交卷确认", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (r != JOptionPane.YES_OPTION) return;
        }
        stopExamTimer();
        int used = (examList.size() * 60) - remainSeconds;
        List<Question> wrongList = new ArrayList<Question>();
        int correct = 0;
        for (Question q : examList) {
            Integer p = examChosen.get(q.id);
            if (p != null && p.intValue() == q.correctIndex) correct++;
            else wrongList.add(q);
        }
        int score = (int) Math.round(100.0 * correct / examList.size());
        STORE.updateBest(score);
        if (!wrongList.isEmpty()) {
            int r = JOptionPane.showConfirmDialog(this, "本次共 " + wrongList.size() + " 道错题，是否加入错题本？",
                    "错题入库", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (r == JOptionPane.YES_OPTION) for (Question w : wrongList) STORE.addWrong(w.id);
        }
        showResult(score, correct, wrongList, used);
    }

    // ==================== 成绩页 ====================

    void showResult(final int score, final int correct, final List<Question> wrongList, final int usedSeconds) {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(BG);
        page.add(header("模考成绩单", "得分 " + score + " 分 · 用时 " + formatTime(usedSeconds), backBtn()), BorderLayout.NORTH);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(BG);
        wrap.setBorder(new EmptyBorder(24, 56, 12, 56));

        JPanel topCard = whiteCard();
        topCard.setLayout(new BorderLayout(24, 0));
        ScoreRing ring = new ScoreRing(score);
        topCard.add(ring, BorderLayout.WEST);

        JPanel lines = new JPanel();
        lines.setOpaque(false);
        lines.setLayout(new BoxLayout(lines, BoxLayout.Y_AXIS));
        lines.add(bigLine("总分 " + score + " 分", scoreColor(score)));
        lines.add(Box.createVerticalStrut(6));
        lines.add(bigLine("答对 " + correct + " 题 · 答错 " + wrongList.size() + " 题", TEXT));
        lines.add(Box.createVerticalStrut(6));
        lines.add(bigLine("正确率 " + Math.round(100.0 * correct / (correct + wrongList.size())) + "% · 用时 " + formatTime(usedSeconds), SUBTLE));
        lines.add(Box.createVerticalStrut(6));
        lines.add(bigLine("历史最佳 " + STORE.getBestScore() + " 分", PURPLE));
        topCard.add(lines, BorderLayout.CENTER);
        wrap.add(topCard, BorderLayout.NORTH);
        wrap.add(Box.createVerticalStrut(16), BorderLayout.CENTER);

        JPanel mid = whiteCard();
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel cap = new JLabel("章节正确率");
        cap.setFont(font(Font.BOLD, 15));
        cap.setForeground(TEXT);
        cap.setAlignmentX(Component.LEFT_ALIGNMENT);
        mid.add(cap);
        mid.add(Box.createVerticalStrut(12));
        LinkedHashMap<String, int[]> by = new LinkedHashMap<String, int[]>();
        for (Question q : examList) {
            int[] v = by.get(q.chapter);
            if (v == null) { v = new int[2]; by.put(q.chapter, v); }
            v[0]++;
            Integer p = examChosen.get(q.id);
            if (p != null && p.intValue() == q.correctIndex) v[1]++;
        }
        for (Map.Entry<String, int[]> e : by.entrySet()) {
            int total = e.getValue()[0], right = e.getValue()[1];
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel lab = new JLabel(e.getKey());
            lab.setFont(font(Font.PLAIN, 13));
            lab.setForeground(TEXT);
            lab.setPreferredSize(new Dimension(280, 22));
            row.add(lab, BorderLayout.WEST);
            row.add(new MiniBar(right, total), BorderLayout.CENTER);
            mid.add(row);
            mid.add(Box.createVerticalStrut(10));
        }
        wrap.add(mid, BorderLayout.CENTER);

        JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 12, 14));
        south.setBackground(BG);
        if (!wrongList.isEmpty()) {
            south.add(primaryBtn("错题回顾（" + wrongList.size() + " 题）", new Runnable() {
                public void run() { startPractice("模考错题回顾", wrongList, false); }
            }));
        }
        south.add(ghostBtn("再来一次", new Runnable() { public void run() { pickExamCount(); } }));
        south.add(ghostBtn("返回首页", new Runnable() { public void run() { showHome(); } }));
        wrap.add(south, BorderLayout.SOUTH);

        JScrollPane sp = new JScrollPane(wrap);
        sp.setBorder(null);
        sp.getViewport().setBackground(BG);
        page.add(sp, BorderLayout.CENTER);
        switchScreen(page);
    }

    // ==================== 错题本 ====================

    void openWrongBook() {
        final java.util.Set<Integer> ids = STORE.wrongIds();
        if (ids.isEmpty()) {
            JOptionPane.showMessageDialog(this, "错题本是空的，先去刷题吧！", "错题本", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        List<Question> list = new ArrayList<Question>();
        for (Question q : BANK) if (ids.contains(q.id)) list.add(q);

        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(BG);
        page.add(header("错题本", "共 " + list.size() + " 题 · 点击选择，可批量移除", backBtn()), BorderLayout.NORTH);

        final DefaultListModel<Question> model = new DefaultListModel<Question>();
        for (Question q : list) model.addElement(q);
        final JList<Question> jl = new JList<Question>(model);
        jl.setFont(font(Font.PLAIN, 14));
        jl.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                Question q = (Question) v;
                JLabel lab = (JLabel) super.getListCellRendererComponent(l, "[" + q.id + "] " + q.shortText(), i, sel, foc);
                lab.setBorder(new EmptyBorder(10, 16, 10, 16));
                if (sel) { lab.setBackground(PRIMARY_LT); lab.setForeground(PRIMARY_DK); }
                else { lab.setBackground(Color.WHITE); lab.setForeground(TEXT); }
                return lab;
            }
        });
        JScrollPane sp = new JScrollPane(jl);
        sp.setBorder(new CompoundBorder(new EmptyBorder(16, 40, 8, 40), new LineBorder(BORDER, 1, true)));
        sp.getViewport().setBackground(Color.WHITE);
        page.add(sp, BorderLayout.CENTER);

        JPanel south = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 12, 12));
        south.setBackground(BG);
        south.add(primaryBtn("开始复习", new Runnable() {
            public void run() {
                java.util.Set<Integer> cur = STORE.wrongIds();
                List<Question> l2 = new ArrayList<Question>();
                for (Question q : BANK) if (cur.contains(q.id)) l2.add(q);
                if (l2.isEmpty()) toast("错题本为空"); else startPractice("错题本复习", l2, true);
            }
        }));
        south.add(ghostBtn("移除所选", new Runnable() {
            public void run() {
                java.util.List<Question> sel = new ArrayList<Question>(jl.getSelectedValuesList());
                for (Question q : sel) STORE.removeWrong(q.id);
                for (Question q : sel) model.removeElement(q);
                toast(sel.isEmpty() ? "请先选择要移除的题目" : ("已移除 " + sel.size() + " 题"));
            }
        }));
        south.add(dangerBtn("清空错题本", new Runnable() {
            public void run() {
                int r = JOptionPane.showConfirmDialog(ExamApp.this, "确定清空全部错题记录吗？", "确认", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (r == JOptionPane.YES_OPTION) { STORE.clearWrong(); showHome(); }
            }
        }));
        south.add(ghostBtn("返回首页", new Runnable() { public void run() { showHome(); } }));
        page.add(south, BorderLayout.SOUTH);
        switchScreen(page);
    }

    // ==================== 通用构件 ====================

    void switchScreen(JComponent c) {
        screenHost.removeAll();
        screenHost.add(c, BorderLayout.CENTER);
        screenHost.revalidate();
        screenHost.repaint();
    }

    JPanel header(String title, String sub, JComponent right) {
        JPanel p = new JPanel(new BorderLayout(16, 0)) {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, PRIMARY, getWidth(), getHeight(), PRIMARY_DK));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        p.setBorder(new EmptyBorder(18, 28, 18, 28));
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(font(Font.BOLD, 21));
        t.setForeground(Color.WHITE);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel s = new JLabel(sub);
        s.setFont(font(Font.PLAIN, 13));
        s.setForeground(new Color(0xDBEAFE));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(t);
        left.add(Box.createVerticalStrut(4));
        left.add(s);
        p.add(left, BorderLayout.CENTER);
        if (right != null) {
            right.setOpaque(false);
            p.add(right, BorderLayout.EAST);
        }
        return p;
    }

    JButton backBtn() {
        JButton b = new JButton("← 首页");
        b.setFont(font(Font.PLAIN, 13));
        b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { showHome(); }
        });
        return b;
    }

    JButton menuBtn(String title, String desc, Color c1, Color c2, final Runnable r) {
        String html = "<html><div style='text-align:left;width:230px'><b style='font-size:17px;color:#FFFFFF'>" + title
                + "</b><br><span style='font-size:12px;color:#E0E7FF'>" + desc + "</span></div></html>";
        RButton rb = new RButton(html, c1);
        rb.hoverBg = c2;
        rb.pressBg = c2;
        rb.setFont(font(Font.PLAIN, 12));
        rb.setHorizontalAlignment(SwingConstants.LEFT);
        rb.setBorder(new EmptyBorder(20, 26, 20, 26));
        rb.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        });
        return rb;
    }

    JButton primaryBtn(String text, final Runnable r) {
        RButton b = new RButton(text, PRIMARY);
        b.hoverBg = PRIMARY_DK;
        b.pressBg = PRIMARY_DK;
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        });
        return b;
    }

    JButton ghostBtn(String text, final Runnable r) {
        RButton b = new RButton(text, Color.WHITE);
        b.setForeground(PRIMARY_DK);
        b.hoverBg = new Color(0xF1F5F9);
        b.pressBg = new Color(0xE2E8F0);
        b.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(9, 18, 9, 18)));
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        });
        return b;
    }

    JButton dangerBtn(String text, final Runnable r) {
        RButton b = new RButton(text, RED);
        b.hoverBg = new Color(0xB91C1C);
        b.pressBg = new Color(0xB91C1C);
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        });
        return b;
    }

    JButton softBtn(String text, final Color fg, final Color bg, final Runnable r) {
        RButton b = new RButton(text, bg);
        b.setForeground(fg);
        b.hoverBg = bg.darker();
        b.pressBg = bg.darker();
        b.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(8, 16, 8, 16)));
        b.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        });
        return b;
    }

    JPanel statCard(String value, String label, Color accent) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(Color.WHITE);
        p.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(18, 10, 18, 10)));
        JLabel v = new JLabel(value, SwingConstants.CENTER);
        v.setFont(font(Font.BOLD, 28));
        v.setForeground(accent);
        v.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel l = new JLabel(label, SwingConstants.CENTER);
        l.setFont(font(Font.PLAIN, 13));
        l.setForeground(SUBTLE);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(v);
        p.add(Box.createVerticalStrut(4));
        p.add(l);
        return p;
    }

    JPanel chips(Question q) {
        JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(chip("第 " + q.id + " 题", new Color(0xF1F5F9), SUBTLE));
        p.add(chip(q.chapter, PRIMARY_LT, PRIMARY_DK));
        String d = q.direction;
        if (d.isEmpty()) d = "笔试";
        if (d.contains("面试")) p.add(chip(d, PURPLE_LT, PURPLE));
        else p.add(chip(d, ORANGE_LT, ORANGE));
        return p;
    }

    JLabel chip(String text, Color bg, Color fg) {
        JLabel l = new JLabel(text) {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setFont(font(Font.PLAIN, 12));
        l.setForeground(fg);
        l.setBackground(bg);
        l.setBorder(new EmptyBorder(4, 10, 4, 10));
        l.setOpaque(false);
        return l;
    }

    JComponent explainPanel(Question q, boolean right) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(right ? GREEN_LT : ORANGE_LT);
        p.setBorder(new CompoundBorder(new LineBorder(right ? new Color(0xBBF7D0) : new Color(0xFDE68A), 1, true),
                new EmptyBorder(12, 14, 12, 14)));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel head = new JLabel((right ? "✓ 回答正确 · 参考答案与解析" : "✗ 回答错误 · 参考答案与解析"));
        head.setFont(font(Font.BOLD, 13));
        head.setForeground(right ? GREEN : ORANGE);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(head);
        p.add(Box.createVerticalStrut(6));
        String body = Question.plain(q.answer);
        if (q.derivative.length() > 0) body += "\n\n衍生提问：" + Question.plain(q.derivative);
        JTextArea ta = textArea(body, font(Font.PLAIN, 14), TEXT);
        ta.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(ta);
        return p;
    }

    JTextArea textArea(String s, Font f, Color fg) {
        JTextArea ta = new JTextArea(s);
        ta.setFont(f);
        ta.setForeground(fg);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setEditable(false);
        ta.setOpaque(false);
        ta.setFocusable(false);
        return ta;
    }

    JLabel bigLine(String s, Color c) {
        JLabel l = new JLabel(s);
        l.setFont(font(Font.BOLD, 17));
        l.setForeground(c);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    JPanel whiteCard() {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(20, 24, 20, 24)));
        return p;
    }

    static String letter(int i) {
        return String.valueOf((char) ('A' + i));
    }

    static String formatTime(int sec) {
        if (sec < 0) sec = 0;
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    static Color scoreColor(int s) {
        return s >= 80 ? GREEN : (s >= 60 ? ORANGE : RED);
    }

    void toast(String msg) {
        JOptionPane pane = new JOptionPane(msg, JOptionPane.INFORMATION_MESSAGE);
        javax.swing.JDialog d = pane.createDialog(this, "提示");
        d.setModal(false);
        d.setLocationRelativeTo(this);
        d.setVisible(true);
        Timer t = new Timer(1500, new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) { d.dispose(); }
        });
        t.setRepeats(false);
        t.start();
    }

    static Font font(int style, int size) {
        Font f = new Font("Microsoft YaHei UI", style, size);
        if ("Dialog".equals(f.getFamily())) return new Font(Font.SANS_SERIF, style, size);
        return f;
    }

    // ==================== 自定义组件 ====================

    /** 圆角按钮 */
    class RButton extends JButton {
        Color bg, hoverBg, pressBg;
        int radius = 14;

        RButton(String text, Color bgColor) {
            super(text);
            this.bg = bgColor;
            this.hoverBg = bgColor;
            this.pressBg = bgColor;
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setForeground(Color.WHITE);
            setFont(font(Font.BOLD, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(9, 20, 9, 20));
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = getModel().isPressed() ? pressBg : (getModel().isRollover() ? hoverBg : bg);
            if (!isEnabled()) c = new Color(0xE5E7EB);
            g2.setColor(c);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 选项行 */
    class OptionRow extends JPanel {
        static final int NORMAL = 0, SELECTED = 1, RIGHT = 2, WRONG = 3, DIM = 4;
        int state = NORMAL;
        Runnable click;
        Color fill = Color.WHITE, edge = BORDER, badgeFg = PRIMARY, bodyFg = TEXT;
        final String letterTxt, body;
        final JLabel badge;

        OptionRow(String letter, String body) {
            this.letterTxt = letter;
            this.body = body;
            setLayout(new BorderLayout(12, 0));
            setOpaque(false);
            badge = new JLabel(letter, SwingConstants.CENTER) {
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(badgeFg.getRed(), badgeFg.getGreen(), badgeFg.getBlue(), 26));
                    g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            badge.setFont(font(Font.BOLD, 14));
            badge.setPreferredSize(new Dimension(30, 30));
            add(badge, BorderLayout.WEST);
            JTextArea ta = textArea(Question.plain(body), font(Font.PLAIN, 15), bodyFg);
            add(ta, BorderLayout.CENTER);
            apply();
        }

        void onClick(final Runnable r) {
            this.click = r;
            MouseAdapter ma = new MouseAdapter() {
                public void mousePressed(MouseEvent e) { if (click != null) click.run(); }
            };
            addMouseListener(ma);
            badge.addMouseListener(ma);
            for (Component c : getComponents()) c.addMouseListener(ma);
        }

        void setState(int s) { this.state = s; apply(); }

        void apply() {
            if (state == NORMAL) { fill = Color.WHITE; edge = BORDER; badgeFg = PRIMARY; }
            else if (state == SELECTED) { fill = PRIMARY_LT; edge = PRIMARY; badgeFg = PRIMARY_DK; }
            else if (state == RIGHT) { fill = GREEN_LT; edge = new Color(0x86EFAC); badgeFg = GREEN; }
            else if (state == WRONG) { fill = RED_LT; edge = new Color(0xFCA5A5); badgeFg = RED; }
            else { fill = new Color(0xF8FAFC); edge = new Color(0xEDF2F7); badgeFg = new Color(0xB6C2D2); }
            for (Component c : getComponents()) if (c instanceof JTextArea) c.setForeground(state == DIM ? new Color(0xB6C2D2) : TEXT);
            badge.setForeground(badgeFg);
            setBorder(new CompoundBorder(new LineBorder(edge, 1, true), new EmptyBorder(10, 14, 10, 14)));
            repaint();
        }

        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 成绩环 */
    class ScoreRing extends JComponent {
        final int score;
        ScoreRing(int score) { this.score = score; setPreferredSize(new Dimension(170, 170)); }
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight(), pad = 14;
            g2.setStroke(new java.awt.BasicStroke(16, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(0xE5E7EB));
            g2.drawArc(pad, pad, w - 2 * pad, h - 2 * pad, 0, 360);
            g2.setColor(scoreColor(score));
            g2.drawArc(pad, pad, w - 2 * pad, h - 2 * pad, 90, -(int) Math.round(3.6 * score));
            FontMetrics fm = g2.getFontMetrics(font(Font.BOLD, 40));
            String s = String.valueOf(score);
            g2.setFont(font(Font.BOLD, 40));
            g2.setColor(scoreColor(score));
            g2.drawString(s, (w - fm.stringWidth(s)) / 2, h / 2 + 6);
            g2.setFont(font(Font.PLAIN, 13));
            g2.setColor(SUBTLE);
            g2.drawString("模拟考试得分", (w - g2.getFontMetrics().stringWidth("模拟考试得分")) / 2, h / 2 + 30);
            g2.dispose();
        }
    }

    /** 章节正确率小条 */
    class MiniBar extends JComponent {
        final int right, total;
        MiniBar(int right, int total) { this.right = right; this.total = total; setPreferredSize(new Dimension(0, 22)); }
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(0xE5E7EB));
            g2.fillRoundRect(0, 2, w, h - 4, 12, 12);
            int bw = total == 0 ? 0 : (int) Math.round(w * 1.0 * right / total);
            Color c = right == total ? GREEN : (right * 2 >= total ? PRIMARY : RED);
            g2.setColor(c);
            g2.fillRoundRect(0, 2, Math.max(bw, 12), h - 4, 12, 12);
            String s = right + "/" + total;
            g2.setFont(font(Font.BOLD, 12));
            g2.setColor(TEXT);
            g2.drawString(s, w - g2.getFontMetrics().stringWidth(s) - 2, h / 2 + 4);
            g2.dispose();
        }
    }

    /** 静态初始化：统一弹窗字体（Windows 系统观感） */
    static class UiSetup {
        static void setup() throws Exception {
            javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
            Font f = font(Font.PLAIN, 14);
            javax.swing.UIManager.put("OptionPane.messageFont", f);
            javax.swing.UIManager.put("OptionPane.buttonFont", f);
            javax.swing.UIManager.put("ComboBox.font", f);
            javax.swing.UIManager.put("List.font", f);
            javax.swing.UIManager.put("Label.font", f);
            javax.swing.UIManager.put("Button.font", f);
        }
    }
}
