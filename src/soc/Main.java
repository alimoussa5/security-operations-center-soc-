package soc;

import javafx.application.Application;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.*;
import javafx.collections.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.Node;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import java.sql.*;
import java.util.Random;

public class Main extends Application {

    // Database Connection Credentials
    private static final String URL = "jdbc:mysql://localhost:3306/soc_demo?serverTimezone=UTC";
    private static final String USER = "root";
    private static final String PASSWORD = "Phamma12$";

    // Dropdown configuration lists
    private static final ObservableList<String> ROLES = 
            FXCollections.observableArrayList("Analyst", "Admin", "SecOps Engineer");
    private static final ObservableList<Integer> CLEARANCE_LEVELS = 
            FXCollections.observableArrayList(1, 2, 3, 4, 5);

    // In-memory data storage linked to the UI tables
    private ObservableList<SecurityPersonnel> personnelData = FXCollections.observableArrayList();
    private ObservableList<ServerNode> serverData = FXCollections.observableArrayList();

    // Global UI Elements required across multiple methods
    private Timeline attackTimer;
    private ProgressBar healthBar;
    private TextArea siemOutput = new TextArea();
    private ListView<String> threatLog = new ListView<>();

    @Override
    public void start(Stage stage) {
        Label title = new Label("🛡 SOC Identity & Threat Management");
        title.setStyle("-fx-font-size:24px; -fx-font-weight:bold; -fx-text-fill: #1A237E;");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Wrap tabs in ScrollPanes for better scaling
        ScrollPane spPersonnel = new ScrollPane(createPersonnelPane()); spPersonnel.setFitToWidth(true);
        ScrollPane spServers = new ScrollPane(createServerPane()); spServers.setFitToWidth(true);
        ScrollPane spIncident = new ScrollPane(createIncidentPane()); spIncident.setFitToWidth(true);

        tabs.getTabs().addAll(
                new Tab("1. Personnel Roster", spPersonnel),
                new Tab("2. Server Access (SIEM)", spServers),
                new Tab("3. Live Threat Radar", spIncident)
        );

        VBox root = new VBox(10, title, tabs);
        root.setPadding(new Insets(10));

        stage.setScene(new Scene(root, 950, 650));
        stage.setTitle("SOC Management System");
        stage.show();

        // Initial database fetch on startup
        loadPersonnel();
        loadServers();
    }

    /* ================= 1. PERSONNEL TAB ================= */
    private Pane createPersonnelPane() {
        TextField tfName = field("Employee Name");
        ComboBox<String> roleBox = new ComboBox<>(ROLES);
        roleBox.setValue("Analyst"); 

        TextField tfCert = field("Certification (Analyst only)");
        ComboBox<Integer> clearanceBox = new ComboBox<>(CLEARANCE_LEVELS);
        clearanceBox.setPromptText("Clearance Level");
        TextField tfOps = field("Active Operations");

        // Dynamic UI Lock: Enables/disables fields based on the selected Role
        roleBox.setOnAction(e -> {
            String selected = roleBox.getValue();
            tfCert.setDisable(!selected.equals("Analyst"));
            clearanceBox.setDisable(selected.equals("Analyst"));
            tfOps.setDisable(!selected.equals("SecOps Engineer"));
        });
        roleBox.fireEvent(new javafx.event.ActionEvent());

        Button add = primary("Hire Personnel");
        Button load = secondary("Refresh DB");
        Button deleteAll = danger("System Reset (Clear All)");

        TableView<SecurityPersonnel> table = new TableView<>(personnelData);
        table.setPrefHeight(260);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        table.getColumns().addAll(
                col("ID", "id", 50),
                col("Name", "name", 120),
                col("Role", "role", 120),
                col("Details", "details", 250) 
        );

        // Handles Database Insertion mapping dynamic inputs to proper SQL columns
        add.setOnAction(e -> {
            try {
                Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
                PreparedStatement p = c.prepareStatement(
                        "INSERT INTO personnel (name, role, cert, clearance, active_ops) VALUES (?,?,?,?,?)");
                p.setString(1, tfName.getText());
                p.setString(2, roleBox.getValue());

                if (roleBox.getValue().equals("Analyst")) {
                    p.setString(3, tfCert.getText()); p.setNull(4, java.sql.Types.INTEGER); p.setNull(5, java.sql.Types.INTEGER);
                } else if (roleBox.getValue().equals("Admin")) {
                    p.setString(3, null); p.setInt(4, clearanceBox.getValue() != null ? clearanceBox.getValue() : 1); p.setNull(5, java.sql.Types.INTEGER);
                } else {
                    p.setString(3, null); p.setInt(4, clearanceBox.getValue() != null ? clearanceBox.getValue() : 5); p.setInt(5, Integer.parseInt(tfOps.getText().isEmpty() ? "0" : tfOps.getText()));
                }
                p.executeUpdate(); p.close(); c.close();
                loadPersonnel();
            } catch (SQLException ex) { alert("DB Error: " + ex.getMessage()); }
        });
        
        load.setOnAction(e -> loadPersonnel());

        // Hard System Reset: clear all table data
        deleteAll.setOnAction(e ->
            confirmDelete("Are you sure you want to wipe all personnel, servers, and logs?", () -> {
                try {
                    Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
                    Statement s = c.createStatement();
                    s.executeUpdate("SET FOREIGN_KEY_CHECKS = 0");
                    s.executeUpdate("TRUNCATE TABLE personnel");
                    s.executeUpdate("TRUNCATE TABLE servers"); 
                    s.executeUpdate("SET FOREIGN_KEY_CHECKS = 1");
                    s.close(); c.close();
                    
                    personnelData.clear(); 
                    serverData.clear(); 
                    siemOutput.clear(); 
                    threatLog.getItems().clear(); 
                } catch (SQLException ex) {
                    alert(ex.getMessage());
                }
            })
        );

        VBox form = new VBox(10, new HBox(10, tfName, roleBox), new HBox(10, tfCert, clearanceBox, tfOps), new HBox(10, add, load, deleteAll));
        return card(new Label("Identity Management"), form, table);
    }
    
    /* ================= 2. SERVERS (SIEM AUTO-BLOCKER) ================= */
    private Pane createServerPane() {
        TextField tfIp = field("IP Address"); TextField tfOs = field("Operating System");
        Button add = primary("Deploy Server");
        ListView<ServerNode> serverList = new ListView<>(serverData); serverList.setPrefHeight(100);

        add.setOnAction(e -> {
            try {
                Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
                PreparedStatement p = c.prepareStatement("INSERT INTO servers (ip_address, os) VALUES (?,?)");
                p.setString(1, tfIp.getText()); p.setString(2, tfOs.getText());
                p.executeUpdate(); p.close(); c.close(); loadServers();
            } catch (SQLException ex) { alert("DB Error: " + ex.getMessage()); }
        });

        ComboBox<ServerNode> serverBox = new ComboBox<>(serverData); serverBox.setPromptText("Target Server");
        ComboBox<SecurityPersonnel> personnelBox = new ComboBox<>(personnelData); personnelBox.setPromptText("Employee");
        Button assignAccess = secondary("Attempt Server Login");
        
        siemOutput.setEditable(false); siemOutput.setPrefHeight(150);
        siemOutput.setStyle("-fx-control-inner-background: black; -fx-text-fill: white; -fx-font-family: monospace;");

        // Access Control Logic: check user before granting server access
        assignAccess.setOnAction(e -> {
            ServerNode node = serverBox.getValue();
            SecurityPersonnel person = personnelBox.getValue();

            if (node != null && person != null) {
                
                // 1. Check if user account is suspended
                if (person.isLocked()) {
                    siemOutput.appendText("[CRITICAL] " + person.getName() + " is LOCKED OUT. Contact IT Admin.\n");
                    return;
                }

                // 2. Process Analyst access (Triggers SIEM Brute Force Defense)
                if (person instanceof Analyst) {
                    person.addStrike();
                    if (person.getStrikes() >= 3) {
                        person.setLocked(true);
                        siemOutput.appendText("\n[SIEM ALERT] BRUTE FORCE DETECTED!\n");
                        siemOutput.appendText(">>> Account " + person.getName().toUpperCase() + " SUSPENDED.\n\n");
                        try {
                            Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
                            PreparedStatement p = c.prepareStatement("UPDATE personnel SET is_locked = 1, strikes = 3 WHERE id = ?");
                            p.setInt(1, person.getId());
                            p.executeUpdate(); p.close(); c.close();
                        } catch (SQLException ex) { }
                    } else {
                        siemOutput.appendText("[DENIED] Analysts cannot access servers. (Strike " + person.getStrikes() + "/3)\n");
                    }
                } 
                // 3. Process Admin/Engineer access (Requires Rank 3 or higher)
                else if (person instanceof Admin && ((Admin)person).getClearance() < 3) {
                    siemOutput.appendText("[DENIED] " + person.getName() + " is only Level " + ((Admin)person).getClearance() + ". Level 3+ required!\n");
                } 
                // 4. Access Granted
                else {
                    siemOutput.appendText("[GRANTED] Root access logged for " + person.getName() + " -> " + node.getIpAddress() + "\n");
                }
            } else {
                alert("Please select both a Server and Personnel.");
            }
        });

        return card(new Label("Infrastructure & Access Control"), new HBox(10, tfIp, tfOs, add), serverList, new Separator(),
                new Label("SIEM Authentication Monitor"), new HBox(10, serverBox, personnelBox, assignAccess), siemOutput);
    }

    /* ================= 3. INCIDENT (ATTACK SIMULATOR) ================= */
    private Pane createIncidentPane() {
        Button btnSimulate = danger("Simulate Cyber Attack");
        Button btnScan = secondary("1. Scan For Engineers");
        Button btnDeploy = primary("2. DEPLOY PROTOCOL");
        btnDeploy.setDisable(true);

        healthBar = new ProgressBar(1.0);
        healthBar.setPrefWidth(400); healthBar.setPrefHeight(25);
        healthBar.setStyle("-fx-accent: lime;");

        Label lblAlert = new Label("SYSTEM SECURE");
        lblAlert.setStyle("-fx-font-size:18px; -fx-font-weight:bold; -fx-text-fill: green;");

        threatLog.setPrefHeight(180);
        threatLog.setStyle("-fx-control-inner-background: #001100; -fx-text-fill: #00FF00; -fx-font-family: monospace;");

        // UI Animation: Simulates system degradation during a cyber attack
        attackTimer = new Timeline(new KeyFrame(Duration.millis(600), event -> {
            double currentHealth = healthBar.getProgress();
            if (currentHealth > 0) {
                healthBar.setProgress(currentHealth - 0.08); 
                if (healthBar.getProgress() < 0.4) healthBar.setStyle("-fx-accent: red;");
            } else {
                lblAlert.setText("CRITICAL FAILURE - DATA ENCRYPTED");
                lblAlert.setStyle("-fx-text-fill: red; -fx-font-weight:bold; -fx-font-size:18px;");
                threatLog.getItems().add(">>> NETWORK HAS BEEN OVERRUN BY RANSOMWARE <<<");
                attackTimer.stop();
                btnDeploy.setDisable(true);
            }
        }));
        attackTimer.setCycleCount(Timeline.INDEFINITE);

        String[] attackTypes = {"Ransomware Variant", "DDoS Attack", "SQL Injection", "Zero-Day Exploit"};

        btnSimulate.setOnAction(e -> {
            if (serverData.isEmpty()) { alert("Deploy a server first!"); return; }
            String target = serverData.get(new Random().nextInt(serverData.size())).getIpAddress();
            String attack = attackTypes[new Random().nextInt(attackTypes.length)];
            
            lblAlert.setText("WARNING: " + attack.toUpperCase() + " DETECTED!");
            lblAlert.setStyle("-fx-text-fill: red; -fx-font-weight:bold; -fx-font-size:18px;");
            threatLog.getItems().add("\n[!] ALARM: Unauth traffic hit " + target);
            
            healthBar.setProgress(1.0); healthBar.setStyle("-fx-accent: orange;");
            btnDeploy.setDisable(false);
            attackTimer.play();
        });

        btnScan.setOnAction(e -> {
            threatLog.getItems().add("Scanning roster for workload capacity...");
            for (SecurityPersonnel p : personnelData) {
                if (p instanceof SecOpsEngineer) {
                    SecOpsEngineer eng = (SecOpsEngineer) p;
                    threatLog.getItems().add("Found SecOps: " + eng.getName() + " (Active Ops: " + eng.getActiveOps() + ")");
                }
            }
        });

        // Smart Routing Algorithm: Iterates through personnel to find the optimal SecOps Engineer based on lowest workload
        btnDeploy.setOnAction(e -> {
            attackTimer.stop();
            healthBar.setProgress(1.0); healthBar.setStyle("-fx-accent: lime;");
            lblAlert.setText("SYSTEM SECURE - THREAT NEUTRALIZED");
            lblAlert.setStyle("-fx-text-fill: green; -fx-font-weight:bold; -fx-font-size:18px;");
            
            threatLog.getItems().add("\n--- ANALYZING ENGINEER WORKLOADS ---");
            
            SecOpsEngineer bestEngineer = null;
            int lowestOps = 999; 

            for (SecurityPersonnel p : personnelData) {
                if (p instanceof SecOpsEngineer) {
                    SecOpsEngineer eng = (SecOpsEngineer) p;
                    if (eng.getActiveOps() < lowestOps) {
                        lowestOps = eng.getActiveOps();
                        bestEngineer = eng;
                    }
                }
            }

            // Executes interface implementation method if a valid engineer is found
            if (bestEngineer != null) {
                threatLog.getItems().add(">>> Auto-Routing attack to: " + bestEngineer.getName().toUpperCase());
                threatLog.getItems().add(">>> Reason: Lowest active operations (" + lowestOps + ")");
                threatLog.getItems().add(bestEngineer.stopAttack());
            } else {
                threatLog.getItems().add("[CRITICAL ERROR] No SecOps Engineers available on roster!");
            }
            
            btnDeploy.setDisable(true);
        });

        return card(new Label("Live Threat Environment"), new HBox(15, btnSimulate), new HBox(10, new Label("Server Health:"), healthBar),
                lblAlert, new Separator(), new HBox(10, btnScan, btnDeploy), threatLog);
    }

    /* ================= DB LOADERS ================= */
    
    // Connects to MySQL, executes SELECT queries, and dynamically creates Polymorphic objects
    private void loadPersonnel() {
        personnelData.clear();
        try {
            Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
            ResultSet r = c.createStatement().executeQuery("SELECT * FROM personnel");
            while (r.next()) {
                SecurityPersonnel sp;
                if (r.getString("role").equals("Analyst")) {
                    sp = new Analyst(r.getInt("id"), r.getString("name"), r.getString("cert"));
                } else if (r.getString("role").equals("Admin")) {
                    sp = new Admin(r.getInt("id"), r.getString("name"), r.getInt("clearance"));
                } else {
                    sp = new SecOpsEngineer(r.getInt("id"), r.getString("name"), r.getInt("clearance"), r.getInt("active_ops"));
                }
                sp.setLocked(r.getBoolean("is_locked"));
                for(int i=0; i<r.getInt("strikes"); i++) sp.addStrike();
                personnelData.add(sp);
            }
        } catch (SQLException e) { alert("Error: " + e.getMessage()); }
    }

    private void loadServers() {
        serverData.clear();
        try {
            Connection c = DriverManager.getConnection(URL, USER, PASSWORD);
            ResultSet r = c.createStatement().executeQuery("SELECT * FROM servers");
            while (r.next()) serverData.add(new ServerNode(r.getInt("server_id"), r.getString("ip_address"), r.getString("os")));
        } catch (SQLException e) {}
    }

    /* ================= UI HELPERS ================= */
    private TextField field(String p) { TextField tf = new TextField(); tf.setPromptText(p); return tf; }
    private Button primary(String t) { return btn(t, "#4CAF50"); }
    private Button secondary(String t) { return btn(t, "#03A9F4"); }
    private Button danger(String t) { return btn(t, "#E53935"); }
    private Button btn(String t, String color) { Button b = new Button(t); b.setStyle("-fx-background-color:" + color + "; -fx-text-fill:white; -fx-font-weight:bold;"); return b; }
    private VBox card(Node... n) { VBox v = new VBox(10, n); v.setPadding(new Insets(15)); v.setStyle("-fx-background-color:white; -fx-background-radius:12; -fx-border-color:#e0e0e0;"); return v; }
    private <T> TableColumn<T, ?> col(String t, String p, int w) { TableColumn<T, Object> c = new TableColumn<>(t); c.setCellValueFactory(new PropertyValueFactory<>(p)); c.setPrefWidth(w); return c; }
    private void alert(String m) { new Alert(Alert.AlertType.INFORMATION, m).show(); }
    private void confirmDelete(String msg, Runnable action) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO);
        a.showAndWait().ifPresent(b -> {
            if (b == ButtonType.YES) action.run();
        });
    }
    public static void main(String[] args) { launch(args); }
}