package soc;

public class Admin extends SecurityPersonnel {
    protected int clearance;

    public Admin(int id, String name, int clearance) {
        super(id, name, "Admin");
        this.clearance = clearance;
    }

    //  Engineer inherit from the admin
    public Admin(int id, String name, String role, int clearance) {
        super(id, name, role);
        this.clearance = clearance;
    }

    public int getClearance() { return clearance; }

    @Override
    public String getDetails() {
        return "Clearance: Level " + clearance;
    }
}