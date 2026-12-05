package phase2;

public abstract class Person implements IPerson {
	
	private int id;
	private String name;
	private String phoneNumber;
	private IBST <ITimeSlot , IRide > schedule;
	
	protected Person(int id, String name, String phoneNumber) {
		this.id = id;
		this.name = name;
		setPhoneNumber(phoneNumber);
		schedule = new BST<ITimeSlot , IRide>();
	}
	
	@Override
	public int getId() {
	    return id;
	}

	@Override
	public String getName() {
	    return name;
	}

	@Override
	public String getPhoneNumber() {
	    return phoneNumber;
	}
	
	@Override
	public void setPhoneNumber(String phoneNumber) {
	    if (phoneNumber == null || phoneNumber.length() != 10) {
	        throw new IllegalArgumentException();
	    }

	    for (int i = 0; i < phoneNumber.length(); i++) {
	        if (phoneNumber.charAt(i) < '0' || phoneNumber.charAt(i) > '9') {
	            throw new IllegalArgumentException();
	        }
	    }

	    this.phoneNumber = phoneNumber;
	}
	
	@Override
	public IBST<ITimeSlot, IRide> getSchedule() {
	    return schedule;
	}
	
	@Override
	public String toString() {
	    return "ID: " + id + ", Name: " + name
	            + ", Phone: " + phoneNumber;
	}
	
	
}
