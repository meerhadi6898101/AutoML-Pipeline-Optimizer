package automl;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * GUI-based AutoML demo. Searches preprocessing/model combinations with MCTS,
 * evaluates candidates on a hold-out split, and ranks them with a priority queue.
 */
public class Main extends JFrame {
    private final JTextField datasetField = new JTextField();
    private final JTextField iterationsField = new JTextField("80", 6);
    private final JComboBox<String> targetBox = new JComboBox<>();
    private final JButton browseButton = new JButton("Browse CSV");
    private final JButton runButton = new JButton("Run AutoML Search");
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel status = new JLabel("Select a CSV dataset to begin.");
    private final JLabel bestLabel = new JLabel("Best Pipeline Found: -");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Rank", "Preprocessing", "Model", "Validation Score", "Visits"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private Path selectedFile;
    private Dataset loaded;
    private String bestPipelineKey = null;

    public Main() {
        super("AutoML Pipeline Optimizer - MCTS + Heaps");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(800, 560));
        buildUI();
    }

    private void buildUI() {
        Color navy = new Color(30, 41, 90);
        Color blue = new Color(45, 105, 210);
        Color purple = new Color(112, 76, 220);
        Color ink = new Color(38, 48, 70);
        Color muted = new Color(105, 117, 140);
        Color page = new Color(240, 244, 252);

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(9, 10, 9, 10));
        root.setBackground(page);

        JPanel header = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setPaint(new GradientPaint(0, 0, navy, getWidth(), getHeight(), purple));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                g2.dispose();
            }
        };
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        JLabel heading = new JLabel("AutoML Pipeline Optimizer");
        heading.setFont(new Font("SansSerif", Font.BOLD, 23));
        heading.setForeground(Color.WHITE);
        JLabel subtitle = new JLabel("MCTS exploration  •  Priority-queue candidate ranking");
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 12));
        subtitle.setForeground(new Color(225, 232, 255));
        header.add(heading);
        header.add(Box.createVerticalStrut(5));
        header.add(subtitle);
        root.add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.setOpaque(false);
        JPanel controls = new JPanel(new GridBagLayout());
        controls.setBackground(Color.WHITE);
        controls.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 227, 241)),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 7, 3, 7);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridx=0; g.gridy=0; g.weightx=0;
        JLabel datasetLabel = new JLabel("Dataset (CSV):");
        styleFieldLabel(datasetLabel, ink);
        controls.add(datasetLabel, g);
        g.gridx=1; g.weightx=1; controls.add(datasetField, g);
        g.gridx=2; g.weightx=0; controls.add(browseButton, g);
        g.gridx=0; g.gridy=1;
        JLabel targetLabel = new JLabel("Target column:");
        styleFieldLabel(targetLabel, ink);
        controls.add(targetLabel, g);
        g.gridx=1; g.gridwidth=2; controls.add(targetBox, g); g.gridwidth=1;
        g.gridx=0; g.gridy=2;
        JLabel iterationLabel = new JLabel("Search iterations:");
        styleFieldLabel(iterationLabel, ink);
        controls.add(iterationLabel, g);
        g.gridx=1; controls.add(iterationsField, g);
        g.gridx=2; controls.add(runButton, g);
        styleTextField(datasetField, ink);
        styleTextField(iterationsField, ink);
        styleCombo(targetBox, ink);
        styleButton(browseButton, blue);
        styleButton(runButton, new Color(20, 158, 123));
        center.add(controls, BorderLayout.NORTH);

        JPanel results = new JPanel(new BorderLayout(6, 7));
        results.setBackground(Color.WHITE);
        results.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(220, 227, 241)),
                BorderFactory.createEmptyBorder(7, 8, 7, 8)));
        JLabel resultsHeading = new JLabel("SEARCH RESULTS");
        resultsHeading.setFont(new Font("SansSerif", Font.BOLD, 13));
        resultsHeading.setForeground(blue);
        results.add(resultsHeading, BorderLayout.NORTH);

        bestLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        bestLabel.setForeground(new Color(28, 105, 91));
        bestLabel.setOpaque(true);
        bestLabel.setBackground(new Color(226, 248, 241));
        bestLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(183, 232, 216)),
                BorderFactory.createEmptyBorder(4, 7, 4, 7)));

        JTable table = new JTable(tableModel);
        table.setRowHeight(22);
        table.setFont(new Font("SansSerif", Font.PLAIN, 12));
        table.setForeground(ink);
        table.setGridColor(new Color(229, 234, 244));
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(218, 231, 255));
        table.setSelectionForeground(ink);
        table.setFillsViewportHeight(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        table.getTableHeader().setForeground(Color.WHITE);
        table.getTableHeader().setBackground(new Color(49, 75, 139));
        table.getTableHeader().setPreferredSize(new Dimension(100, 27));
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                    boolean focus, int row, int column) {
                Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, column);
                boolean isBestPipeline = bestPipelineKey != null
                        && row >= 0 && row < t.getRowCount()
                        && (String.valueOf(t.getValueAt(row, 1)) + "|" + String.valueOf(t.getValueAt(row, 2)))
                                .equals(bestPipelineKey);
                if (!selected) {
                    if (isBestPipeline) {
                        c.setBackground(new Color(211, 246, 226)); // Highlight the best pipeline row
                        c.setForeground(new Color(16, 105, 73));
                        c.setFont(t.getFont().deriveFont(Font.BOLD));
                    } else {
                        c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(242, 246, 253));
                        c.setForeground(ink);
                        c.setFont(t.getFont());
                    }
                }
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 8));
                return c;
            }
        });
        JPanel resultBody = new JPanel(new BorderLayout(0, 6));
        resultBody.setOpaque(false);
        resultBody.add(bestLabel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(224, 230, 241)));
        resultBody.add(scroll, BorderLayout.CENTER);
        results.add(resultBody, BorderLayout.CENTER);
        center.add(results, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(6, 4));
        footer.setOpaque(false);
        progress.setStringPainted(true);
        progress.setFont(new Font("SansSerif", Font.BOLD, 11));
        progress.setForeground(new Color(45, 105, 210));
        progress.setBackground(new Color(222, 230, 244));
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(100, 16));
        status.setFont(new Font("SansSerif", Font.PLAIN, 11));
        status.setForeground(muted);
        footer.add(progress, BorderLayout.NORTH);
        footer.add(status, BorderLayout.SOUTH);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        browseButton.addActionListener(e -> chooseFile());
        runButton.addActionListener(e -> startSearch());
        targetBox.addActionListener(e -> { if (loaded != null) status.setText("Target: " + targetBox.getSelectedItem()); });
    }

    private void styleFieldLabel(JLabel label, Color color) {
        label.setFont(new Font("SansSerif", Font.BOLD, 12));
        label.setForeground(color);
    }

    private void styleTextField(JTextField field, Color color) {
        field.setFont(new Font("SansSerif", Font.PLAIN, 12));
        field.setForeground(color);
        field.setBackground(new Color(249, 251, 255));
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(205, 215, 234)),
                BorderFactory.createEmptyBorder(4, 7, 4, 7)));
    }

    private void styleCombo(JComboBox<String> combo, Color color) {
        combo.setFont(new Font("SansSerif", Font.PLAIN, 12));
        combo.setForeground(color);
        combo.setBackground(new Color(249, 251, 255));
        combo.setBorder(BorderFactory.createLineBorder(new Color(205, 215, 234)));
        combo.setPreferredSize(new Dimension(180, 28));
    }

    private void styleButton(JButton button, Color background) {
        button.setFont(new Font("SansSerif", Font.BOLD, 12));
        button.setForeground(Color.WHITE);
        button.setBackground(background);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setOpaque(true);
    }

    private void chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose a CSV dataset");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            selectedFile = chooser.getSelectedFile().toPath();
            datasetField.setText(selectedFile.toString());
            try {
                loaded = Dataset.load(selectedFile);
                targetBox.removeAllItems();
                for (String col : loaded.headers) targetBox.addItem(col);
                targetBox.setSelectedIndex(loaded.headers.length - 1);
                status.setText("Loaded " + loaded.rows.length + " rows and " + loaded.headers.length + " columns.");
                tableModel.setRowCount(0);
                bestPipelineKey = null;
                bestLabel.setText("Best Pipeline Found: -");
            } catch (Exception ex) {
                loaded = null;
                JOptionPane.showMessageDialog(this, "Could not load CSV:\n" + ex.getMessage(),
                        "Dataset Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void startSearch() {
        if (loaded == null) {
            JOptionPane.showMessageDialog(this, "Please select a valid CSV dataset first.");
            return;
        }
        int iterations;
        try { iterations = Integer.parseInt(iterationsField.getText().trim()); }
        catch (NumberFormatException ex) { iterations = -1; }
        if (iterations < 1 || iterations > 5000) {
            JOptionPane.showMessageDialog(this, "Enter iterations between 1 and 5000."); return;
        }
        int target = targetBox.getSelectedIndex();
        if (target < 0) return;
        runButton.setEnabled(false); browseButton.setEnabled(false);
        tableModel.setRowCount(0); progress.setValue(0);
        bestPipelineKey = null;
        bestLabel.setText("Best Pipeline Found: Searching...");
        Dataset snapshot = loaded;
        int count = iterations;
        new SwingWorker<SearchResult, Integer>() {
            @Override protected SearchResult doInBackground() {
                return new Optimizer(snapshot, target, count, this::publish).run();
            }
            @Override protected void process(List<Integer> chunks) {
                int p = chunks.get(chunks.size()-1); progress.setValue(p);
                status.setText("Exploring pipeline configurations... " + p + "%");
            }
            @Override protected void done() {
                runButton.setEnabled(true); browseButton.setEnabled(true);
                try {
                    SearchResult result = get();
                    tableModel.setRowCount(0);
                    int rank=1;
                    for (Candidate c : result.ranked) {
                        tableModel.addRow(new Object[]{rank++, c.preprocessing, c.model,
                                String.format(Locale.US, "%.4f", c.score), c.visits});
                    }
                    Candidate b = result.best;
                    bestPipelineKey = b.preprocessing + "|" + b.model;
                    Main.this.repaint();
                    bestLabel.setText(String.format(Locale.US,
                            "Best Pipeline Found: %s + %s | Validation score: %.4f",
                            b.preprocessing, b.model, b.score));
                    status.setText("Search completed. " + result.evaluated + " unique configurations evaluated. "
                            + "Score: accuracy for classification, R² for numeric targets.");
                    progress.setValue(100);
                } catch (InterruptedException | ExecutionException ex) {
                    status.setText("Search failed.");
                    JOptionPane.showMessageDialog(Main.this, ex.getCause()==null?ex.toString():ex.getCause().getMessage(),
                            "Search Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}

class Dataset {
    final String[] headers;
    final String[][] rows;
    private Dataset(String[] h, String[][] r) { headers=h; rows=r; }
    static Dataset load(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        if (lines.size() < 4) throw new IOException("CSV must contain a header and at least three data rows.");
        String[] headers = split(lines.get(0));
        List<String[]> data = new ArrayList<>();
        for (int i=1;i<lines.size();i++) {
            if (lines.get(i).trim().isEmpty()) continue;
            String[] row=split(lines.get(i));
            if (row.length != headers.length) continue;
            data.add(row);
        }
        if (data.size()<3) throw new IOException("Not enough valid rows. Check that every row has the same number of columns.");
        return new Dataset(headers, data.toArray(new String[0][]));
    }
    // Handles common quoted CSV fields; intended for ordinary comma-separated datasets.
    private static String[] split(String line) {
        List<String> out=new ArrayList<>(); StringBuilder b=new StringBuilder(); boolean q=false;
        for(int i=0;i<line.length();i++){
            char c=line.charAt(i);
            if(c=='"'){ if(q && i+1<line.length() && line.charAt(i+1)=='"'){b.append('"');i++;} else q=!q; }
            else if(c==',' && !q){out.add(b.toString().trim());b.setLength(0);}
            else b.append(c);
        }
        out.add(b.toString().trim()); return out.toArray(new String[0]);
    }
}

class Candidate {
    final String preprocessing, model, key;
    double score;
    int visits;
    Candidate(String p,String m){preprocessing=p;model=m;key=p+"|"+m;}
}
class SearchResult {
    final Candidate best; final List<Candidate> ranked; final int evaluated;
    SearchResult(Candidate b,List<Candidate> r,int n){best=b;ranked=r;evaluated=n;}
}
interface Progress { void update(int value); }

class Optimizer {
    private final Dataset data; private final int target, iterations; private final Progress progress;
    private final String[] preprocess={"None","Standardize","Min-Max"};
    private final String[] models={"Majority/Mean Baseline","1-Nearest Neighbor","3-Nearest Neighbors","Decision Stump"};
    private final Map<String,Candidate> candidates=new LinkedHashMap<>();
    private final Random random=new Random(42);
    private final int[][] children=new int[12][12];
    private final int[] visits=new int[12];
    private final double[] reward=new double[12];
    private final Candidate[] arms=new Candidate[12];

    Optimizer(Dataset d,int t,int it,Progress p){data=d;target=t;iterations=it;progress=p;
        int k=0; for(String pp:preprocess) for(String mm:models) arms[k++]=new Candidate(pp,mm);
    }

    SearchResult run() {
        // MCTS-style UCB tree: root selects a pipeline arm; each arm is evaluated by hold-out validation.
        for(int i=0;i<iterations;i++){
            int arm=selectArm(i);
            Candidate c=arms[arm];
            if(!candidates.containsKey(c.key)){
                c.score=evaluate(c); candidates.put(c.key,c);
            } else {
                // Repeated rollouts refine the arm's average reward without duplicating table rows.
                c.score=(c.score*c.visits + evaluate(c))/(c.visits+1);
            }
            c.visits++; visits[arm]++; reward[arm]+=c.score;
            progress.update((int)(((i+1)*100.0)/iterations));
        }
        PriorityQueue<Candidate> heap=new PriorityQueue<>((a,b)->Double.compare(b.score,a.score));
        heap.addAll(candidates.values());
        List<Candidate> ranked=new ArrayList<>();
        while(!heap.isEmpty()) ranked.add(heap.poll());
        return new SearchResult(ranked.get(0),ranked, candidates.size());
    }

    private int selectArm(int total) {
        // First explore every action, then use the UCB1 score.
        for(int i=0;i<arms.length;i++) if(visits[i]==0) return i;
        double best=Double.NEGATIVE_INFINITY; int selected=0;
        for(int i=0;i<arms.length;i++){
            double mean=reward[i]/visits[i];
            double ucb=mean + Math.sqrt(2.0*Math.log(total+1)/visits[i]);
            if(ucb>best){best=ucb;selected=i;}
        }
        return selected;
    }

    private double evaluate(Candidate c) {
        int n=data.rows.length, cols=data.headers.length;
        List<Integer> features=new ArrayList<>();
        for(int j=0;j<cols;j++) if(j!=target) features.add(j);
        if(features.isEmpty()) return 0;
        List<String> labels=new ArrayList<>();
        for(String[] row:data.rows) if(!labels.contains(row[target])) labels.add(row[target]);
        boolean classification=labels.size()<=Math.max(20,(int)Math.sqrt(n)) && !isNumericColumn(target);
        int[] order=new int[n]; for(int i=0;i<n;i++) order[i]=i;
        // Deterministic shuffle for repeatable hold-out validation.
        Random r=new Random(1234); for(int i=n-1;i>0;i--){int j=r.nextInt(i+1);int t=order[i];order[i]=order[j];order[j]=t;}
        int train=Math.max(1,(int)(n*0.8)); if(train>=n) train=n-1;
        double[][] x=new double[n][features.size()];
        for(int i=0;i<n;i++) for(int f=0;f<features.size();f++){
            String s=data.rows[i][features.get(f)];
            try{x[i][f]=Double.parseDouble(s);}catch(Exception e){x[i][f]=Math.abs(s.hashCode()%10000)/10000.0;}
        }
        scale(x,order,train,c.preprocessing);
        if(classification){
            int correct=0;
            for(int z=train;z<n;z++){
                int idx=order[z]; String prediction=predictClass(c,x,order,train,idx,labels);
                if(prediction.equals(data.rows[idx][target])) correct++;
            }
            return (double)correct/(n-train);
        } else {
            double mean=0; for(int z=0;z<train;z++) mean+=number(data.rows[order[z]][target]); mean/=train;
            double ssTot=0,ssRes=0;
            for(int z=train;z<n;z++){
                int idx=order[z]; double actual=number(data.rows[idx][target]);
                double pred=predictNumber(c,x,order,train,idx,mean);
                ssRes+=Math.pow(actual-pred,2); ssTot+=Math.pow(actual-mean,2);
            }
            if(ssTot==0) return ssRes==0?1:0;
            return Math.max(-1,Math.min(1,1-ssRes/ssTot));
        }
    }
    private boolean isNumericColumn(int col){for(String[] row:data.rows)try{Double.parseDouble(row[col]);}catch(Exception e){return false;}return true;}
    private double number(String s){try{return Double.parseDouble(s);}catch(Exception e){return 0;}}
    private void scale(double[][] x,int[] order,int train,String method){
        if(method.equals("None")) return;
        for(int f=0;f<x[0].length;f++){
            double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY,mean=0;
            for(int z=0;z<train;z++){double v=x[order[z]][f];min=Math.min(min,v);max=Math.max(max,v);mean+=v;}
            mean/=train; double sd=0; for(int z=0;z<train;z++)sd+=Math.pow(x[order[z]][f]-mean,2); sd=Math.sqrt(sd/train);
            for(int i=0;i<x.length;i++){
                if(method.equals("Standardize")) x[i][f]=sd==0?0:(x[i][f]-mean)/sd;
                else x[i][f]=max==min?0:(x[i][f]-min)/(max-min);
            }
        }
    }
    private String predictClass(Candidate c,double[][] x,int[] order,int train,int idx,List<String> labels){
        if(c.model.equals("Majority/Mean Baseline")){
            Map<String,Integer> counts=new HashMap<>(); for(int z=0;z<train;z++){String y=data.rows[order[z]][target];counts.put(y,counts.getOrDefault(y,0)+1);}
            return counts.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        }
        if(c.model.equals("Decision Stump")){
            // A simple one-feature threshold stump using the strongest target separation.
            int bestF=0; double bestScore=-1;
            for(int f=0;f<x[0].length;f++){double m0=0,m1=0;for(int z=0;z<train;z++){if(data.rows[order[z]][target].equals(labels.get(0)))m0+=x[order[z]][f];else m1+=x[order[z]][f];}
                double score=Math.abs(m0-m1);if(score>bestScore){bestScore=score;bestF=f;}}
            double threshold=0;for(int z=0;z<train;z++)threshold+=x[order[z]][bestF];threshold/=train;
            Map<String,Integer> low=new HashMap<>(),high=new HashMap<>();
            for(int z=0;z<train;z++){int ri=order[z];Map<String,Integer> map=x[ri][bestF]<threshold?low:high;String y=data.rows[ri][target];map.put(y,map.getOrDefault(y,0)+1);}
            Map<String,Integer> map=x[idx][bestF]<threshold?low:high;
            return map.isEmpty()?labels.get(0):map.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        }
        int k=c.model.startsWith("1-")?1:3;
        PriorityQueue<int[]> nearest=new PriorityQueue<>((a,b)->Integer.compare(b[0],a[0]));
        for(int z=0;z<train;z++){int ri=order[z];int d=(int)Math.min(Integer.MAX_VALUE/2,distance(x[idx],x[ri])*1000000);nearest.add(new int[]{d,ri});if(nearest.size()>k)nearest.poll();}
        Map<String,Integer> votes=new HashMap<>();for(int[] a:nearest){String y=data.rows[a[1]][target];votes.put(y,votes.getOrDefault(y,0)+1);}
        return votes.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(labels.get(0));
    }
    private double predictNumber(Candidate c,double[][] x,int[] order,int train,int idx,double mean){
        if(c.model.equals("Majority/Mean Baseline")) return mean;
        int k=c.model.startsWith("1-")?1:c.model.startsWith("3-")?3:1;
        PriorityQueue<double[]> pq=new PriorityQueue<>((a,b)->Double.compare(b[0],a[0]));
        for(int z=0;z<train;z++){int ri=order[z];double d=distance(x[idx],x[ri]);pq.add(new double[]{d,ri});if(pq.size()>k)pq.poll();}
        if(c.model.equals("Decision Stump")) return mean;
        double sum=0;for(double[] a:pq)sum+=number(data.rows[(int)a[1]][target]);return pq.isEmpty()?mean:sum/pq.size();
    }
    private double distance(double[] a,double[] b){double s=0;for(int i=0;i<a.length;i++)s+=Math.pow(a[i]-b[i],2);return s;}
}
