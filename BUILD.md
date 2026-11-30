# Building the Elevator Project

Build the entire elevator project, including each team's individual piece.

## Repository layout

```
elevator/
├── pom.xml                      Root pom.xml build
├── run-demo.sh                  Starts whole elevator and the test script
├── build/                       POMs that build each submodule
│   ├── software-bus/pom.xml
│   ├── elevator-motion/pom.xml
│   ├── elevator-door-assembly/pom.xml
│   └── command-center/pom.xml
├── Passenger_Devices/           Pasenger Facing Devices
│   ├── pom.xml
│   ├── src/main/java/...
│   └── test-script.txt
├── Software_Bus/                Git submodule
├── Elevator_Motion/             Git submodule
├── Elevator_Door_Assembly/      Git submodule
└── Command_Center/              Git submodule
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
Compile and install all elevator submodules.

## 2. Build one piece of the elevator

Use `-pl` with the artifactId to run a specific module from the root directory.

```bash
mvn -pl :Software_Bus clean install
mvn -pl :Elevator_Motion clean install
mvn -pl :Elevator_Door_Assembly clean install
mvn -pl :command-center clean install
mvn -pl :Passenger_Devices clean install
```

`Passenger_Devices` depends on `Software_Bus`. Install `Software_Bus` first or use this command:

```bash
mvn -pl :Software_Bus,:Passenger_Devices clean install
```

## 3. Run each piece

Start the Software Bus first and use a separate terminal for each program. Every program connects to the one bus on 127.0.0.1:6000.

### Software Bus (port 6000)

```bash
mvn -pl :Software_Bus compile exec:java -Dexec.mainClass=SoftwareBus.SBMain "-Dexec.args=6000"
```

### Passenger Facing Devices

Install `Software_Bus` once, and again whenever it changes:

```bash
mvn -pl :Software_Bus install -DskipTests
```

Then run the panels:

```bash
mvn -pl :Passenger_Devices javafx:run "-Djavafx.args=127.0.0.1 6000 test-script.txt"
```

Arguments are `<bus host> <bus port> <script file>`.

### Command Center

```bash
mvn -pl :command-center javafx:run "-Djavafx.args=--connect 127.0.0.1 6000"
```

### Elevator Motion

```bash
mvn -pl :Elevator_Motion javafx:run "-Djavafx.args=--bus=127.0.0.1:6000"
```

### Elevator Door Assembly

```bash
mvn -pl :Elevator_Door_Assembly javafx:run
```

# 4. Run everything with the test script using run-demo

From the repo root:

```bash
./run-demo.sh
```
Runs the entire elevator project with the input of a test script file.