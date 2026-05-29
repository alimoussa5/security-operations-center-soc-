package soc;

public class ServerNode {

    private int id;
    private String ipAddress; 
    private String os;        

    // Your List of Array exactly as requested!
    private SecurityPersonnel[] accessList = new SecurityPersonnel[100];
    private int accessCount = 0;

    public ServerNode(int id, String ipAddress, String os) {
        this.id = id;
        this.ipAddress = ipAddress;
        this.os = os;
    }

    public ServerNode(String ipAddress, String os) {
        this.ipAddress = ipAddress;
        this.os = os;
    }

    public int getId() { return id; }
    public String getIpAddress() { return ipAddress; }
    public String getOs() { return os; }

    // Adds personnel into the Array List and checks for duplicates
    public void grantAccess(SecurityPersonnel p) {
        if (p == null) return;

        for (int i = 0; i < accessCount; i++) {
            if (accessList[i].getId() == p.getId()) return; 
        }

        if (accessCount < accessList.length) {
            accessList[accessCount++] = p;
        }
    }

    public SecurityPersonnel[] getAccessList() { return accessList; }
    public int getAccessCount() { return accessCount; }

    @Override
    public String toString() {
        return os + " Server (" + ipAddress + ")";
    }
}