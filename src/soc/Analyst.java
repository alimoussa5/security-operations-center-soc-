package soc;

public class Analyst extends SecurityPersonnel {
    private String cert;

    public Analyst(int id, String name, String cert) {
        super(id, name, "Analyst");
        this.cert = cert;
    }

    public String getCert() { return cert; }

    @Override
    public String getDetails() {
        return "Certification: " + cert;
    }
}