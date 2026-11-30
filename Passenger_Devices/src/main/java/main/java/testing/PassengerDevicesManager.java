package main.java.testing;

import Utilities.Topics;
import main.java.Panel.Direction;
import main.java.Panel.ElevatorPanel.ElevatorPanel;
import main.java.Panel.FloorPanel.FloorPanel;
import Utilities.Message;
import Utilities.Protocol;
import javafx.application.Platform;

import java.io.*;
import java.net.Socket;
import java.util.*;

public class PassengerDevicesManager implements AutoCloseable {
    private static final int[] PANEL_TOPICS = {Topics.CABIN_STATUS, Topics.ARRIVAL_CHIME, Topics.BUZZER,
            Topics.CLEAR_BUTTONS, Topics.CLEAR_REQUEST};
    private static final long POLL_INTERVAL = 50;

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final Set<Integer> scriptSubscriptions = new HashSet<>();

    // panel references
    private final Map<Integer, ElevatorPanel> elevatorPanels = new HashMap<>();
    private final Map<Integer, FloorPanel> floorPanels = new HashMap<>();

    private volatile boolean running = true;

    public PassengerDevicesManager(String ip, int port) throws IOException {
        socket = new Socket(ip,port);
        socket.setSoTimeout(5000);

        in = socket.getInputStream();
        out = socket.getOutputStream();

        System.out.println("Connected to bus at " + ip + ":" + port);

        register();
        for (int topic : PANEL_TOPICS) { subscribe(topic, Topics.ALL); }

        Thread poller = new Thread(this::pollLoop, "bus-poller");
        poller.setDaemon(true);
        poller.start();
    }

    /**
     * Run the list of commands from a test script
     */
    public void run(List<String> commands) throws IOException, InterruptedException {
        for (String line : commands) {
            line = line.trim();
            if (line.isBlank() || line.startsWith("#")) continue;

            String[] parts = line.split("\\s+");
            switch (parts[0].toUpperCase()) {
                case "SUBSCRIBE" -> subscribe(parseTopic(parts[1]), Integer.parseInt(parts[2]));
                case "POST" -> {
                    int topic = parseTopic(parts[1]);
                    int subtopic = Integer.parseInt(parts[2]);
                    int[] payload = new int[parts.length - 3];
                    for (int i = 0; i < payload.length; i++) { payload[i] = Integer.parseInt(parts[3 + i]); }
                    Message message = Message.ofPayload(topic, subtopic, payload);
                    publish(message);
                    if (isPanelTopic(topic)) deliver(message);
                }
                case "GET" -> {
                    Message m = getNext(parseTopic(parts[1]), Integer.parseInt(parts[2]));
                    if (m != null) deliver(m);
                }
                case "PAUSE" -> Thread.sleep(Long.parseLong(parts[1]));
                default -> throw new IllegalArgumentException("Unknown Command: " + parts[0]);
            }
        }
    }

    // parse a topic given by a number or string
    private static int parseTopic(String text) {
        try { return Integer.parseInt(text);
        } catch (NumberFormatException ignored) { }

        for (int topic = 1; topic < Protocol.FIRST_COMMAND; topic++) {
            if (Topics.topicName(topic).equalsIgnoreCase(text)) return topic;
        }
        throw new IllegalArgumentException("Unknown topic: " + text);
    }

    /**
     * Register with the bus by asking for an id and verifying it
     */
    private synchronized void register() throws IOException {
        Protocol.writeMessage(out, Message.of(Protocol.REGISTER, 0, 0));
        Message reply = Protocol.readMessage(in);
        if (reply == null || reply.subtopic() == 0) throw new IOException("Bus registration failed.");
        System.out.println("Registered with the bus as client: " + reply.subtopic());
    }

    /**
     * subscribe to something on the software bus, taking in a topic and subtopic
     */
    private synchronized void subscribe(int topic, int subtopic) throws IOException {
        if (!scriptSubscriptions.add(topic * 256 + subtopic)) return;
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, topic, subtopic));
        System.out.printf("Subscribed to: Topic %d (%s), Subtopic %d%n", topic, Topics.topicName(topic), subtopic);
    }

    /**
     * publish a message to the software bus with the topic and subtopic
     */
    private synchronized void publish(Message message) {
        try {
            Protocol.writeMessage(out, message);
            System.out.println("Posted: " + message);
        } catch (IOException e) {
            System.err.println("Could not publish event: " + e.getMessage());
        }
    }

    // get the next message waiting in line
    private synchronized Message getNext(int topic, int subtopic) throws IOException {
        Protocol.writeMessage(out, Message.of(Protocol.GET, topic, subtopic));
        Message reply = Protocol.readMessage(in);
        if (reply == null) throw new IOException("Disconnected from Bus");
        return reply.topic() == Protocol.NO_MESSAGE ? null : reply;
    }

    // keep polling for a message from the bus
    private void pollLoop() {
        try {
            while (running) {
                boolean anyMessages = false;
                for (int topic : PANEL_TOPICS) {
                    Message m;
                    while ((m = getNext(topic, Topics.ALL)) != null) {
                        deliver(m);
                        anyMessages = true;
                    }
                }
                if (!anyMessages) Thread.sleep(POLL_INTERVAL);
            }
        } catch (IOException e) {
            if (running) System.err.println("Bus polling stopped: " + e);
        } catch (InterruptedException ignored) { }
    }

    // ensure that a topic is relevant to panels or exists
    private static boolean isPanelTopic(int topic) {
        for (int t : PANEL_TOPICS) { if (t == topic) return true; }
        return false;
    }

    // distribute a message
    private void deliver(Message message) { Platform.runLater(() -> distribute(message)); }

    /**
     * distribute a message from the software bus to the panel components that need to be informed
     */
    private void distribute(Message message) {
        int elevatorNumber = message.subtopic();
        System.out.println("Received: " + message);

        switch (message.topic()) {
            // elevator panel commands
            case Topics.CABIN_STATUS -> {
                int floor = message.payload(2);
                Direction direction = Direction.fromValue(message.payload(3));
                ElevatorPanel panel = elevatorPanels.get(elevatorNumber);
                if (panel != null) {
                    panel.updateFloorDisplay(floor);
                    panel.updateDirDisplay(direction);
                }
                for (FloorPanel floorPanel : floorPanels.values()) {
                    floorPanel.updateElevatorStatus(elevatorNumber, floor, direction);
                }
            }
            case Topics.ARRIVAL_CHIME -> {
                ElevatorPanel panel = elevatorPanels.get(elevatorNumber);
                if (panel != null) panel.ding();
                FloorPanel floorPanel = floorPanels.get(message.payload(1));
                if (floorPanel != null) floorPanel.ding();
            }
            case Topics.BUZZER -> {
                ElevatorPanel panel = elevatorPanels.get(elevatorNumber);
                if (panel != null) {
                    if (message.flag(1)) panel.playBuzz();
                    else panel.stopBuzz();
                }
            }
            case Topics.CLEAR_BUTTONS -> {
                ElevatorPanel panel = elevatorPanels.get(elevatorNumber);
                if (panel != null) panel.resetBtn(message.payload(1));
            }
            case Topics.CLEAR_REQUEST -> {
                FloorPanel floorPanel = floorPanels.get(message.payload(1));
                if (floorPanel != null) floorPanel.updateDirection(Direction.fromValue(Message.DIR_IDLE));
            }
            default -> System.out.println("Unknown topic: " + message.topic() + " will be ignored.");
        }
    }

    // add an elevator panel to the collection
    public void addElevatorPanel(ElevatorPanel panel) {
        int elevatorNumber = panel.getElevatorNum();
        elevatorPanels.put(elevatorNumber, panel);
        panel.setFloorButtonRequestHandler(floorNumber -> publish(Message.cabinCall(elevatorNumber, floorNumber)));
        panel.setKeyStateHandler(inserted -> publish(Message.key(elevatorNumber, inserted)));
    }

    // add a floor panel to the collection
    public void addFloorPanel(FloorPanel panel) {
        int floorNumber = panel.getFloorNumber();
        floorPanels.put(floorNumber, panel);
        panel.setDirectionRequestHandler(direction -> {
            long value = direction.toValue();
            if (value == Message.DIR_UP) publish(Message.upCall(floorNumber));
            else if (value == Message.DIR_DOWN) publish(Message.downCall(floorNumber));
        });
        panel.setAlarmHandler((floor, alarmOn) -> { if (alarmOn) publish(Message.fire(true)); });
    }

    // close socket
    @Override
    public void close() throws IOException {
        running = false;
        socket.close();
    }
}