# Building the Elevator Project

Build the entire elevator project, including each team's individual piece.

## Repository layout

```
elevator/
├── pom.xml                      Root pom.xml build
├── build/                       POMs that build each submodule
│   ├── software-bus/pom.xml
│   ├── elevator-motion/pom.xml
│   ├── elevator-door-assembly/pom.xml
│   └── command-center/pom.xml
├── Passenger_Devices/           Pasenger Facing Devices
│   ├── pom.xml
│   ├── src/main/java/...
│   └── test-script.txt
├── Software_Bus/                Git submodule (untouched)
├── Elevator_Motion/             Git submodule (untouched)
├── Elevator_Door_Assembly/      Git submodule (untouched)
└── Command_Center/              Git submodule (untouched)
```

| Maven artifactId         | Source it builds                                   | Entry point                  |
|--------------------------|----------------------------------------------------|------------------------------|
| `Software_Bus`           | `Software_Bus/src`                                 | `SoftwareBus.SBMain`         |
| `Elevator_Motion`        | `Elevator_Motion/src` + `resources`                | `Main`                       |
| `Elevator_Door_Assembly` | `Elevator_Door_Assembly/src` + `control-center/src`| `Main`                       |
| `command-center`         | `Command_Center/command-center/src`                | `commandcenter.Main`         |
| `Passenger_Devices`      | `Passenger_Devices/src`                            | `PassengerFacingMain`        |

Build output goes to each source's own build folder, for example `build/software-bus/target/`.

## 1. Build everything

From the repo root:

```bash
mvn clean install
```

This compiles all five modules and installs them into your local Maven repository (`~/.m2`). `Passenger_Devices` needs the installed `Software_Bus` jar.

## 2. Build one piece of the elevator

Use `-pl` with the artifactId. Run from the repo root.

```bash
mvn -pl :Software_Bus clean install
mvn -pl :Elevator_Motion clean install
mvn -pl :Elevator_Door_Assembly clean install
mvn -pl :command-center clean install
mvn -pl :Passenger_Devices clean install
```

`Passenger_Devices` depends on `Software_Bus`. Install `Software_Bus` first (or build both in one command):

```bash
mvn -pl :Software_Bus,:Passenger_Devices clean install
```

## 3. Run each piece

Start the Software Bus first, since everything else connects to it. Use a separate terminal for each program.

### Software Bus (port 6000)

```bash
mvn -pl :Software_Bus compile exec:java -Dexec.mainClass=SoftwareBus.SBMain "-Dexec.args=6000"
```

Alternative without Maven's launcher, after it has been compiled:

```bash
java -cp build/software-bus/target/classes SoftwareBus.SBMain 6000
```

### Passenger Facing Devices

Install `Software_Bus` once (and again whenever it changes):

```bash
mvn -pl :Software_Bus install
```

Then run the panels:

```bash
mvn -pl :Passenger_Devices javafx:run "-Djavafx.args=127.0.0.1 6000 test-script.txt"
```

Arguments are `<bus host> <bus port> <script file>`. The script path is relative to `Passenger_Devices/`, so `test-script.txt` must live in that folder.

### Command Center

```bash
mvn -pl :command-center javafx:run
```

Check `Command_Center/README.md` for any bus host or port arguments. If it takes them, pass them with `"-Djavafx.args=..."` as above.

### Elevator Motion

```bash
mvn -pl :Elevator_Motion javafx:run
```

See `Elevator_Motion/README.md` for arguments and for the harness and check classes under `src/checks` and `src/harness`.

### Elevator Door Assembly

```bash
mvn -pl :Elevator_Door_Assembly javafx:run
```

The module also contains a `Makefile` from the original team, which is not used by this build. See `Elevator_Door_Assembly/README.md` for usage and arguments.