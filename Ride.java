package phase2;

public abstract class Ride implements IRide {
	private int rideId;
	private String PickupLocation;
	private String DropoffLocation;
	private ITimeSlot TimeSlot;
	private IDriver Driver;

	public Ride(int rideId, String pickupLocation, String dropoffLocation, ITimeSlot timeSlot, IDriver driver) {
		this.rideId = rideId;
		PickupLocation = pickupLocation;
		DropoffLocation = dropoffLocation;
		TimeSlot = timeSlot;
		Driver = driver;
	}

	public int getRideId() {
		return rideId;
	}

	public String getPickupLocation() {
		return PickupLocation;
	}

	public String getDropoffLocation() {
		return DropoffLocation;
	}

	public ITimeSlot getTimeSlot() {
		return TimeSlot;
	}

	public IDriver getDriver() {
		return Driver;
	}

	@Override
	public int compareTo(IRide other) {
		if (this.rideId > other.getRideId())
			return 1;
		else if (this.rideId < other.getRideId())
			return -1;
		else
			return 0;
	}

	@Override
	public String toString() {
		String s = "Ride ID: " + rideId + ", Pick Up Location: " + PickupLocation + ", Drop off Location: "
				+ DropoffLocation + ", Time Slot: " + TimeSlot + ", Driver: " + Driver;
		return s;
	}

}
