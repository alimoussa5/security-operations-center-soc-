package soc;

public class SecOpsEngineer extends Admin implements EmergencyProtocol {
    private int activeOps;

    public SecOpsEngineer(int id, String name, int clearance, int activeOps) {
        super(id, name, "SecOps Engineer", clearance); // Steals clearance from Admin
        this.activeOps = activeOps;
    }

    public int getActiveOps() { return activeOps; }

    @Override
    public String getDetails() {
        return "Clearance: Lvl " + clearance + " | Active Ops: " + activeOps;
    }

    
    @Override
    public String stopAttack() {
        return ">> DEPLOYING " + name.toUpperCase() + " TO STOP CYBER ATTACK <<";
    }
}