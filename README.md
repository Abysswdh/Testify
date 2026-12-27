<p align="center">
  <img src="src/main/resources/com/example/images/logo.png" alt="Testify Logo" width="260" />
</p>

<h1 align="center">Testify</h1>

<p align="center">
  <strong>by Group 8 LD20 OOP</strong><br />
  A JavaFX + Maven desktop study application that turns structured study files into interactive <strong>Anki-style flashcards</strong> and <strong>graded quizzes</strong>.
</p>

Inspired by how *osu!* manages downloadable beatmap packages, Testify lets students generate or import study decks into an offline folder-based library, while giving teachers a PIN-protected Deck Builder to author and export encrypted `.tfy` packages.

---

## Features & What's Included

### Student Mode (Default)
- **Folder-Based Local Library:** Filter decks by folder, search by title/author/file, and move any deck to another folder in one click (`<Folder> ▾`). Decks are stored offline as real subfolders under `~/.testify/decks/<Folder>/`.
- **Multi-Format Import with Folder Prompt:** Import `.txt`, `.tfy` (plain or encrypted), `.csv` / `.tsv`, and `.md` files via `+ Import` or drag-and-drop. Testify validates the file first, then prompts you to pick an existing folder or type a new folder name.
- **Create Tab (AI Self-Study Guide):** Copy a ready-to-use AI prompt that generates a `.txt` deck from your PPT, PDF, or study notes (with two-way `caesar:13:` anti-spoiler answer encoding), complete with a 4-step Notepad/download guide.
- **Anki-Style Flashcard Mode:** Click the card (or press `Space`) to reveal the answer, then rate recall with `Again (1)` to re-queue the card or `Good (2)` to mark it mastered.
- **Graded Quiz Mode:** Practice with randomized MCQ options and Short Answer questions, keyboard shortcuts (`1`-`4` / `A`-`D` to select, `Enter` to submit/advance), auto-focused text input, instant grading feedback, and **Retry Missed** on the summary screen.
- **Score History:** Automatically saves quiz results to `~/.testify/history.tsv` with one-click **Retake**.

### Teacher Mode (PIN-Protected)
- **PIN Access Gate:** Click `Teacher` in the top bar and enter the Teacher PIN (default: `1234`, stored locally in `~/.testify/teacher.pin`). Click `Exit Teacher` to return to Student Mode.
- **Deck Builder & Preview/Edit:** Build new decks from a zero-scroll form (supports `FLASH`, `MCQ`, and `SHORT`, plus an editable Folder dropdown), or click **Preview & Edit** on any existing deck to inspect answers, add/remove cards, edit metadata, and save changes.
- **Encrypted `.tfy` Export (`TFY1`):** Export decks as binary encrypted `.tfy` packages (GZIP + AES-256-GCM) that can only be opened inside Testify.
- **Focused Teacher Workspace:** Flashcards, Quiz, and Score History are hidden in Teacher Mode so teachers focus on authoring, organizing, exporting, and deleting decks.

### Included Starter Decks
On first launch (when `~/.testify/decks/` is empty), Testify seeds two sample decks:
1. **Java OOP Fundamentals** (`Computer Science`): 3 `FLASH`, 2 `MCQ`, 1 `SHORT`
2. **Database Basics** (`Database`): 2 `FLASH`, 2 `MCQ`, 1 `SHORT`

---

## Deck Formats

### Plain-Text Study Deck (`.txt` / plain `.tfy`)
Used for AI-generated self-study decks and manual notes (`Topic:` is optional since you choose the folder on import):

```ini
[Metadata]
Title: Java OOP Fundamentals
Author: AI Generated

[Cards]
FLASH | What is encapsulation? | caesar:13:Ohaqyvat qngn naq zrgubqf juvyr uvqvat vagreany fgngr
MCQ | Which keyword is used to inherit a class in Java? | caesar:13:rkgraqf | implements; inherits; super
SHORT | Which method is the entry point of a JavaFX Application? | caesar:13:fgneg
```

- **Card Types:**
  - `FLASH | Question | Answer`
  - `MCQ | Question | Correct Answer | Distractor1; Distractor2; Distractor3`
  - `SHORT | Question | Short Answer`
- **Escaping Pipes:** Write literal `|` characters inside text as `\|`.
- **Anti-Spoiler Encoding (`AnswerCodec`):** Plain answers work as-is, or answers can be encoded with `caesar:<shift>:`, `lock:` (XOR + Base64), `rev:`, or `b64:`.

### Encrypted Teacher Package (`.tfy` / `TFY1`)
Created by Teacher Mode (`Save to Library` / `Export .tfy`). Uses a `TFY1` binary header + 12-byte random IV + AES-256-GCM ciphertext over GZIP-compressed deck content so answers cannot be read in a text editor.

### External Formats Supported on Import
- **CSV / TSV (`.csv`, `.tsv`):** Imports Quizlet/Anki-style comma- or tab-separated flashcards.
- **Markdown (`.md`):** Imports `Q:`/`A:`, heading blocks, bold bullet lists (`- **Term**: Definition`), `Term :: Definition`, or embedded `FLASH`/`MCQ`/`SHORT` lines.

---

## OOP Concepts Implemented

| Concept | Where It Is Applied |
| --- | --- |
| **Encapsulation** | Private fields, validated setters (`Deck.setTopic`), and unmodifiable views (`List.copyOf`, `Collections.unmodifiableList`) in `Deck`, `StudyItem`, `User`, `StudyQueue`, and `LibraryService`. |
| **Abstraction & Inheritance** | Abstract `StudyItem` (`Flashcard`, `MultipleChoiceQuestion`, `ShortAnswerQuestion`), abstract `User` (`StudentUser`, `TeacherUser`), and `App extends Application`. |
| **Interface** | `DeckParser` implemented by `EncryptedTfyDeckParser`, `TfyDeckParser`, `CsvDeckParser`, `MarkdownDeckParser`, and `DeckParserRegistry`. |
| **Polymorphism** | Dynamic parser dispatch in `DeckParserRegistry`, polymorphic `StudyItem` handling (`formatDetails()`, `checkAnswer()`, `getType()`) in `QuizController` and `CreatorController`, and role-based `User` capabilities in `LibraryController`. |
| **Overriding & Overloading** | `@Override` across `StudyItem` subclasses (`formatDetails`), `User` subclasses (`canStudy`, `canCreateDeck`, etc.), and parsers; overloaded `parse(...)`, `serialize(...)`, `importDeck(...)`, and constructors. |
| **Generic Class** | Bounded generic `StudyQueue<T extends StudyItem>` managing active-recall queues and mastered-item tracking in `FlashcardController`. |
| **Exception Handling** | Custom checked `InvalidDeckFormatException`, `IOException`, and `GeneralSecurityException` handling across parsers, `TfyPackageCodec`, `AnswerCodec`, and UI controllers. |
| **Collections** | `ArrayList` (decks, history, draft/missed items), `HashSet` (`masteredItems` in `StudyQueue`), `Hashtable` (`deckIndex` for O(1) lookup in `LibraryService`), plus `HashMap` and `TreeSet`. |
| **Class Relations** | Composition (`Deck` -> `StudyItem`, `LibraryService` -> `QuizRecord`/`deckIndex`), Aggregation (`DeckParserRegistry` -> `DeckParser`, `StudyQueue` -> `StudyItem`), Association (controllers <-> `Deck`/`LibraryService`), Dependency (parsers -> `AnswerCodec`/`TfyPackageCodec`). |

For the full Indonesian project report (plain text), see [LAPORAN.md](LAPORAN.md).

---

## Prerequisites

Install these tools once in order (standardized on **Java 25**):

| Tool | Purpose | Download |
| --- | --- | --- |
| **Git for Windows** | Clones the repository from GitHub and pulls/pushes updates | [Git for Windows](https://git-scm.com/download/win) |
| **Eclipse Temurin JDK 25 (64-bit)** | Provides Java (`java`) and the Java compiler (`javac`) | [Eclipse Temurin JDK 25](https://adoptium.net/temurin/releases/?version=25) |
| **Apache Maven** | Builds the project and resolves JavaFX dependencies from `pom.xml` | [Apache Maven](https://maven.apache.org/install.html) |

> **Important:** Use **JDK 25** to match the rest of the team. Do **not** install the JavaFX SDK separately; Maven automatically resolves JavaFX dependencies declared in `pom.xml`. You can use any Java-compatible IDE or code editor you prefer.

---

## Installation Guide (Windows)

### 1. Install Git for Windows
1. Open the [Git for Windows download page](https://git-scm.com/download/win).
2. Download the **Windows x64** installer (choose **ARM64** only on an ARM-based Windows PC).
3. Run the installer with default options, keeping the option that makes Git available from the command line / third-party software.
4. Close and reopen your terminal (e.g., PowerShell) and verify:
   ```powershell
   git --version
   ```

### 2. Install Eclipse Temurin JDK 25
Install a **JDK** (not only a JRE) so both `java` and `javac` are available.
1. Open [Eclipse Temurin JDK 25 downloads](https://adoptium.net/temurin/releases/?version=25).
2. Select **Version 25**, **JDK**, **Windows**, and **x64** (or **ARM64** for ARM PCs), then download the `.msi` installer.
3. Run the `.msi` installer and keep the options to **Add to PATH** and **Set `JAVA_HOME`** enabled.
4. Close and reopen PowerShell and verify both report version 25:
   ```powershell
   java --version
   javac --version
   ```
   > If `JAVA_HOME` is not set automatically, find the installed Temurin JDK folder inside `Program Files` and set `JAVA_HOME` to that exact path in Windows Environment Variables.

### 3. Install Apache Maven
1. Open the [Apache Maven installation page](https://maven.apache.org/install.html) and download the latest stable **Binary zip archive**.
2. Extract it to a simple folder such as `C:\Tools\apache-maven` (the folder should contain a `bin` subfolder with `mvn.cmd`).
3. Open Windows Search -> **Edit the system environment variables** -> **Environment Variables**.
4. Under **User variables**, edit **Path** and add the Maven `bin` folder (e.g., `C:\Tools\apache-maven\bin`).
5. Save all dialogs, reopen PowerShell, and verify:
   ```powershell
   mvn --version
   ```
   Confirm the output shows both the Apache Maven version and **Java version 25**.

---

## Clone the Repository

> Do **not** download the GitHub ZIP if you plan to collaborate with Git. Always clone so you can pull and push changes.

1. Open PowerShell in the folder where you keep your coding projects (for example, `cd C:\code`).
2. Clone the repository:
   ```powershell
   git clone https://github.com/Abysswdh/Testify.git
   cd Testify
   ```
3. Open the `Testify` folder (the folder containing `pom.xml`) in your preferred IDE or code editor.

---

## Compile and Run

Open a terminal in the project root (the folder where `pom.xml` is located).

### One-Time Tool Verification
```powershell
git --version
java --version
javac --version
mvn --version
```

### Compile Only
```powershell
mvn compile
```

### Run the Application
```powershell
mvn javafx:run
```

---

## Project Structure

```text
Testify/
├── pom.xml
├── README.md
├── LAPORAN.md
└── src/
    └── main/
        ├── java/
        │   ├── module-info.java
        │   └── com/example/
        │       ├── App.java
        │       ├── controller/
        │       │   ├── CreatorController.java
        │       │   ├── FlashcardController.java
        │       │   ├── LibraryController.java
        │       │   └── QuizController.java
        │       ├── model/
        │       │   ├── Deck.java
        │       │   ├── Flashcard.java
        │       │   ├── MultipleChoiceQuestion.java
        │       │   ├── QuizRecord.java
        │       │   ├── ShortAnswerQuestion.java
        │       │   ├── StudentUser.java
        │       │   ├── StudyItem.java
        │       │   ├── StudyQueue.java
        │       │   ├── TeacherUser.java
        │       │   └── User.java
        │       ├── parser/
        │       │   ├── AnswerCodec.java
        │       │   ├── CsvDeckParser.java
        │       │   ├── DeckParser.java
        │       │   ├── DeckParserRegistry.java
        │       │   ├── EncryptedTfyDeckParser.java
        │       │   ├── InvalidDeckFormatException.java
        │       │   ├── MarkdownDeckParser.java
        │       │   ├── TfyDeckParser.java
        │       │   └── TfyPackageCodec.java
        │       └── service/
        │           └── LibraryService.java
        └── resources/
            └── com/example/
                ├── styles.css
                ├── fonts/
                │   ├── GoogleSansFlex-Regular.ttf
                │   ├── GoogleSansFlex-Medium.ttf
                │   ├── GoogleSansFlex-SemiBold.ttf
                │   └── GoogleSansFlex-Bold.ttf
                ├── images/
                │   ├── logo.png
                │   └── logo-icon.png
                └── view/
                    ├── creator.fxml
                    ├── flashcard.fxml
                    ├── library.fxml
                    └── quiz.fxml
```

> `target/` and `out/` are generated build outputs (ignored by Git); do not edit or commit them.

---

## Everyday Git Workflow

### First-Time Git Identity Setup
If Git asks you to identify yourself, run (using your GitHub email):
```powershell
git config --global user.name "Your Name"
git config --global user.email "you@example.com"
```

### Before Starting Work
```powershell
git pull
```
*(If a merge conflict occurs, stop and coordinate with the teammate who edited the same file.)*

### After Making Changes
```powershell
git status
git add .
git commit -m "Describe your change"
git push
```
