# AutoML Pipeline Optimizer (Java Swing)

A GUI-based Java project for **AutoML Pipeline Optimizer with Monte Carlo Tree Search and Heaps**.

## Features
- Swing desktop GUI with CSV dataset selection.
- Target-column selection and configurable search iterations.
- MCTS-style UCB1 exploration across 12 pipeline configurations.
- Candidate ranking using a max-priority queue (heap).
- Progress bar, best-pipeline summary, and ranked results table.
- Hold-out evaluation: accuracy for categorical targets; R² for numeric targets.

## Requirements
- JDK 17 or later (JDK 11 may also work).
- Visual Studio Code with the **Extension Pack for Java**.

## Run in VS Code
1. Extract this ZIP folder.
2. Open the extracted `AutoML_Pipeline_Optimizer` folder in VS Code.
3. Install the Extension Pack for Java if VS Code asks.
4. Open `src/main/java/automl/Main.java`.
5. Click **Run** above `main`, or use the Run Java control.
6. Click **Browse CSV**, select a dataset, choose its target column, set iterations, and click **Run AutoML Search**.

No external libraries or Maven setup are required.

## Dataset format
Use a normal CSV file with a header row. Each row should have the same number of columns. Select the column you want to predict as the target. Other columns are used as input features. Numeric feature values are preferred; text feature values are converted to deterministic numeric codes in this educational implementation.

Example:
```csv
age,income,bought
22,25000,no
35,52000,yes
41,61000,yes
28,33000,no
```

## Algorithms and scope
- Search actions: 3 preprocessing choices (`None`, `Standardize`, `Min-Max`) × 4 model choices.
- MCTS selection uses UCB1 to balance exploration and exploitation.
- A max-priority queue ranks evaluated pipeline candidates by validation score.
- Models are lightweight educational implementations: majority/mean baseline, 1-NN, 3-NN, and a simple decision-stump option.
- Uses a deterministic 80/20 hold-out split for repeatability.

**Important:** This is a functional academic prototype, not a production AutoML framework. It supports ordinary CSV files and simplified model implementations; it does not currently perform cross-validation, advanced missing-value handling, or automatic feature-type inference.

## Compact colorful layout
The GUI uses a more compact layout so the full ranked list (up to 12 pipeline combinations) can fit in the results area at the default window size on typical desktop displays. The window remains resizable; very small window sizes may require scrolling.
## Project Output

### Output 1
![Output 1](WhatsApp%20Image%202026-12-27%20at%207.56.04%20PM.jpeg)

### Output 2
![Output 2](WhatsApp%20Image%202026-12-27%20at%207.56.30%20PM.jpeg)

### Output 3
![Output 3](WhatsApp%20Image%202026-12-27%20at%207.56.56%20PM.jpeg)

---

## Project Information

**Project Name:** AutoML Pipeline Optimizer Using Monte Carlo Tree Search and Heaps

**Project Type:** Java GUI-Based Project

**Subject:** Data Structures and Algorithms (DSA)

## Author
Saira Gul
⭐ Thank you for visiting my project!

