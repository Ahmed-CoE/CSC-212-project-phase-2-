package phase2;

public class PrivateRide extends Ride implements IPrivateRide {
	private IRider rider;

	public PrivateRide(int rideId, String pickupLocation, String dropoffLocation, ITimeSlot timeSlot, IRider rider,
			IDriver driver) {
		super(rideId, pickupLocation, dropoffLocation, timeSlot, driver);
		this.rider = rider;
	}

	public IRider getRider() {
		return rider;
	}

	public boolean hasRider(int riderId) {
		return rider.getId() == riderId;
	}
}
