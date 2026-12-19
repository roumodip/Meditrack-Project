# MediTrack

MediTrack is a command-line clinic for practicing Core Java. Register a fictional patient, choose a doctor, book a visit and print a receipt. Save a clinic to a local CSV file and reopen it in another session.

**Use fictional data only.** Records are stored in plain text. This teaching application has no authentication, encryption, audit trail or clinical decision support.

## Group Members
1. Rajya Lakshmi Yemineni ([Rift-Rumbled-unicorn] (https://github.com/Rift-Rumbled-unicorn))
2. Roumodip Das ([@roumodip](https://github.com/roumodip))
3. Sai Nikhila Indirala([SainikhilaI](https://github.com/SainikhilaI))

## Selected bonus features

| Option | Implementation | How to demonstrate it |
| --- | --- | --- |
| **A — File I/O & Persistence (10 points)** | CSV storage for patients, notes, doctors and appointments using try-with-resources | Choose **17** to locate the CSV, **18** to save, then restart with `--loadData`. |
| **B — Design Patterns (10 points)** | Singleton, Factory, Observer, Strategy and Template Method | Book and confirm a visit to see notifications. Use **16** to compare consultation and extended bills with different pricing policies. |

## Try it in a minute

From the project root with JDK 21 on Linux, macOS or Git Bash, run the following commands.

```sh
./meditrack.sh test
java -jar build/meditrack.jar --demo
java -jar build/meditrack.jar
```

The test command compiles the sources, builds an executable JAR and runs the dependency-free manual suite. The demo runs in memory and leaves saved files alone. Windows PowerShell commands and terminal screenshots are in [Setup instructions](docs/Setup_Instructions.md).

### Sample demo output

The demo books tomorrow at 10:30 in the machine's local time zone. This run used a fictional patient and doctor.

```text
MediTrack | Fictional consultation
Patient #1 Mira Sen (age 29) | 2025550101 | mira@example.com
Doctor #1 Dr Ravi Rao (age 41) | 2025550102 | rao@example.com | CARDIOLOGY | INR 800.00
[Clinic] Booked Appointment #1 2026-12-20 10:30 | Mira Sen with Dr Ravi Rao | PENDING | INR 800.00
[Clinic] Confirmed appointment #1
Appointment #1 | Subtotal 800.00 | Discount 80.00 | Tax 36.00 | Total INR 756.00
Demo complete. No files changed.
```

## Verify the supplied test plan

[View the results and Java assertions for each test ID](docs/Test_Cases.md). Both Java 8 and Java 21 passed the 24 core checks and all 69 applicable numbered cases. The test runner reports TC_80 separately because that scenario depends on the optional AI feature.

```sh
sh meditrack.sh test
sh meditrack.sh test TC_22 TC_74 TC_79
```

To run the complete suite with just a Java runtime and the packaged JAR, use `java -cp build/meditrack.jar com.airtribe.meditrack.test.TestRunner`. The console tests start new JVMs, each using a temporary data directory. Restart tests reuse that case’s folder. A failed case prints its ID and the run returns a nonzero status.

## Run your first visit

The table assumes a new clinic. Use the IDs printed by your own session if they differ.

| Choose | Enter when prompted | What to check |
| --- | --- | --- |
| **1** Add patient | `Mira Sen`, `29`, `2025550101`, `mira@example.com` | The patient receives ID 1. |
| **7** Add doctor | `Dr Ravi Rao`, `41`, `2`, `800.00`, `2025550102`, `rao@example.com` | Doctor 1 is a cardiologist. |
| **12** Book | `1`, `1`, a future date and time in `yyyy-MM-dd HH:mm` | Appointment 1 is pending. Use a minute value of 00 or 30. |
| **14** Confirm | `1` | The visit is eligible for billing. |
| **16** Bill | `1`, `1` for consultation, `2` for member | The total is INR 756.00. |
| **17** Data file | No input | The full CSV path and the kinds of records saved appear. |
| **18** Save, then **0** Exit | No input | The application writes `data/clinic.csv`. |

Restart with `java -jar build/meditrack.jar --loadData`. Use **13** to list visits, **19** to view a visit by ID and **15** to cancel one. The cancellation releases the slot and preserves the visit in the history. Choose **18** again to persist changes.

**Billing and saved data.** A saved visit retains the fee agreed at booking. Option **16** prints a receipt. For a pending visit it asks whether to confirm before billing. Answering `n` leaves the visit pending. Cancelled visits cannot be billed. Reprinting a receipt never records a payment. To recalculate it after reloading, select the confirmed appointment and the same visit type and discount policy. The receipt, tax, discount and total are not stored in the CSV.

### IDs and contact details

- **Separate counters.** A new clinic starts at patient 1, doctor 1 and appointment 1. Adding three patients before creating the first doctor still gives that doctor ID 1. Rejected entries do not consume IDs. Deletion and cancellation never reset a counter.
- **Unique contacts.** Each patient and doctor needs a phone number and an email address. A match on either field in either directory blocks the change. People may share a name. Editing a record can retain its own contacts. Press Enter at either contact prompt to keep its value.
- **Phone comparison.** The app stores 7 to 15 digits. It ignores spaces, parentheses, dots, hyphens and a leading plus sign. Use a consistent country code because the app never infers one. For example, `(202) 555-0101` matches `2025550101`.
- **Email comparison.** The app trims whitespace and stores lowercase addresses. `Mira@Example.com` matches `mira@example.com`.
- **Older saves.** Open an existing `data/clinic.csv` with `--loadData`. Existing IDs and appointment links stay intact. Each counter resumes above the highest existing ID of its own type. Use **3** or **9** to complete profiles marked “Contact details needed”. Saving with **18** upgrades the CSV to version 2. Keep a copy of the original file if you also use the previous app.

### Other controls

- Patients use **2** for the directory, **3** to edit, **4** to delete, **5** to search by ID, name or age, and **6** to add a note. Search by ID to see notes.
- Doctors use **8** for the directory, **9** to edit, **10** to delete, and **11** to search by ID, part of a name or specialization. Choose **11**, **3**, **2** to find cardiologists. The directory shows each doctor’s specialization and consultation fee.
- A saved file triggers a load prompt on ordinary startup. Declining exits safely. With `--loadData`, a missing or zero-byte file starts an empty clinic. A malformed file is left intact and the app reports the error before exiting.
- Use **0** to exit normally. When changes are pending, choose `y` to save, `n` to discard or Enter to resume. Closing standard input discards unsaved work.
- A separate data folder can be selected with `java -Dmeditrack.data=training -jar build/meditrack.jar`. Use the same property when reopening.

## Build, test and inspect

| Command | Result |
| --- | --- |
| `./meditrack.sh build` | Compiles with the Java 8 API and creates `build/meditrack.jar` |
| `./meditrack.sh test` | Runs the 24 core checks and the supplied test plan |
| `./meditrack.sh test --core` | Runs the 24 core checks only |
| `./meditrack.sh test TC_74 TC_75` | Runs selected cases by their supplied IDs |
| `./meditrack.sh run --demo` | Rebuilds and runs the example |
| `./meditrack.sh run --loadData` | Rebuilds and loads a saved snapshot |
| `./meditrack.sh docs` | Generates the JavaDoc site at `build/api/index.html` |

The source root is [com.airtribe.meditrack](src/main/java/com/airtribe/meditrack). Start with [Main](src/main/java/com/airtribe/meditrack/Main.java) or [TestRunner](src/main/java/com/airtribe/meditrack/test/TestRunner.java). The standard library is the only runtime dependency.

## Project guide

- [Setup instructions and screenshots](docs/Setup_Instructions.md)
- [JVM report with bytecode inspection commands](docs/JVM_Report.md)
- [Design decisions, UML diagram and pricing](docs/Design_Decisions.md)
- [Requirements and verification checklist](docs/Requirements_Checklist.md)

## Collaboration

Create a topic branch from the current integration branch. Make focused commits, run the tests and regenerate the API documentation before opening a PR. Include the scenario you checked and any changes to the CSV format. Keep `data/`, `build/` and real patient information out of version control.
