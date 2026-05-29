package soc;

interface EmergencyProtocol {  //interface
    String stopAttack();
}
public abstract class SecurityPersonnel {
    protected int id;
    protected String name;
    protected String role;
    
    protected int strikes = 0;
    protected boolean isLocked = false;

    public SecurityPersonnel(int id, String name, String role) {
        this.id = id;
        this.name = name;
        this.role = role;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getRole() { return role; }
    
    public int getStrikes() { return strikes; }
    public void addStrike() { this.strikes++; }
    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { this.isLocked = locked; }

    public abstract String getDetails();
} 

