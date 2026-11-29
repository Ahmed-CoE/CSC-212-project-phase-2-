package phase2;

public class SharedRide extends Ride implements ISharedRide {
	private IBST<Integer, IRider> participants;

	public SharedRide(int rideId, String pickupLocation, String dropoffLocation, ITimeSlot timeSlot, IDriver driver) {
		super(rideId, pickupLocation, dropoffLocation, timeSlot, driver);
		participants = new BST<>();
	}

	public LinkedList<IRider> getParticipants() {
		return participants.inOrder();
	}

	public boolean addParticipant(IRider rider) {
		return participants.insert(rider.getId(), rider);
	}

	public boolean removeParticipantById(int riderId) {
		if (participants.findKey(riderId)) {
			participants.removeKey(riderId);
			return true;
		}
		return false;
	}

	public boolean isEmpty() {
		return participants.empty();
	}

	public boolean hasRider(int riderId) {
		return participants.findKey(riderId);
	}
}
