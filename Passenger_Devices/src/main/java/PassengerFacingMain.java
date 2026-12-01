package main.java;

import main.java.Panel.ElevatorPanel.ElevatorPanel;
import main.java.Panel.FloorPanel.FloorPanel;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import main.java.testing.PassengerDevicesManager;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.GridPane;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Runs the one floor demonstration of the passenger facing devices
 */
public class PassengerFacingMain extends Application {
    private PassengerDevicesManager passengerDevicesManager;
    private Thread scriptThread;

    public static void main(String[] args) { launch(args); }

    @Override
    public void start(Stage stage) throws Exception {
        List<String> args = getParameters().getRaw();
        if (args.size() != 3) {
            System.out.println("Usage: java Main <ip> <port> <test-file>");
            Platform.exit();
            return;
        }

        String ip = args.get(0);
        int port = Integer.parseInt(args.get(1));
        Path testScript = Path.of(args.get(2));
        List<String> commands = Files.readAllLines(testScript);

        passengerDevicesManager = new PassengerDevicesManager(ip, port);

        GridPane cabinGrid = new GridPane();
        cabinGrid.setHgap(20);
        cabinGrid.setVgap(20);
        cabinGrid.setPadding(new Insets(20));

        //loop to create 4 elevator panels
        for (int elevator = 1; elevator <= 4; elevator++) {
            ElevatorPanel panel = new ElevatorPanel(elevator);
            passengerDevicesManager.addElevatorPanel(panel);

            VBox panelCard = new VBox(10, new Label("Elevator " + elevator), panel.getGui());
            panelCard.setPadding(new Insets(10));

            int index = elevator - 1;
            cabinGrid.add(panelCard, index % 2, index / 2);
        }

        ScrollPane cabinScroll = new ScrollPane(cabinGrid);
        cabinScroll.setFitToWidth(true);

        TabPane floorTabs = new TabPane();
        floorTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        //loop to create all 10 floor panels
        for (int floor = 1; floor <= 10; floor++) {
            FloorPanel panel = new FloorPanel(floor);
            passengerDevicesManager.addFloorPanel(panel);

            Tab floorTab = new Tab("Floor " + floor, panel.getGui());
            floorTab.setClosable(false);
            floorTabs.getTabs().add(floorTab);
        }

        TabPane mainTabs = new TabPane();
        mainTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab cabinsTab = new Tab("Elevator Panels", cabinScroll);
        cabinsTab.setClosable(false);
        mainTabs.getTabs().add(cabinsTab);

        Tab floorsTab = new Tab("Floor Panels", floorTabs);
        floorsTab.setClosable(false);
        mainTabs.getTabs().add(floorsTab);

        stage.setTitle("Elevator Passenger Panels");
        stage.setScene(new Scene(mainTabs, 1000, 850));
        stage.show();

//        ElevatorPanel elevatorPanel = new ElevatorPanel(1);
//        passengerDevicesManager.addElevatorPanel(elevatorPanel);
//        VBox elevatorRoot = new VBox(10, new Label("Elevator 1"), elevatorPanel.getGui());
//        elevatorRoot.setPadding(new Insets(15));
//
//        stage.setTitle("Elevator 1 Panel");
//        stage.setScene(new Scene(elevatorRoot));
//        stage.show();
//
//        FloorPanel floorPanel = new FloorPanel(1);
//        passengerDevicesManager.addFloorPanel(floorPanel);
//        VBox floorRoot = new VBox(10, new Label("Floor 1 Panel"), floorPanel.getGui());
//        floorRoot.setPadding(new Insets(15));
//
//        Stage floorStage = new Stage();
//        floorStage.setTitle("Floor 1 Panel");
//        floorStage.setScene(new Scene(floorRoot));
//        floorStage.show();

        scriptThread = new Thread(() -> {
            try {
                passengerDevicesManager.run(commands);
            } catch (Exception e) {
                System.err.println("Test script failed: " + e.getMessage());
                e.printStackTrace();
            }
        }, "manager-test-script");

        scriptThread.setDaemon(true);
        scriptThread.start();
    }

    @Override
    public void stop() throws Exception {
        if (scriptThread != null) scriptThread.interrupt();
        if (passengerDevicesManager != null) passengerDevicesManager.close();
    }
}