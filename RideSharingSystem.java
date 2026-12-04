package phase2;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;

public  class RideSharingSystem implements IRideSharingSystem {

	private IBST<Integer, IRider> ridersById = new BST<>();
	private IBST<String, IBST<Integer, IRider>> ridersByName = new BST<>();
	private IBST<String, IBST<Integer, IRider>> ridersByHomeCity = new BST<>();

	private IBST<Integer, IDriver> driversById = new BST<>();
	private IBST<String, IDriver> driversByPlate = new BST<>();
	private IBST<VehicleType, IBST<Integer, IDriver>> driversByVehicleType = new BST<>();

	private IBST<Integer, IRide> ridesById = new BST<>();
	private IBST<String, IBST<Integer, IRide>> ridesByPickupLocation = new BST<>();
	private IBST<IDateTime, IBST<Integer, IRide>> ridesByPickupTime = new BST<>();

	private int nextRideId = 1;

	public RideSharingSystem() {
	}

	@Override
	public int loadRidesFromCSV(String ridesFilePath) {
		if (ridesFilePath == null) {
			return -1;
		}

		BufferedReader openedReader;
		try {
			openedReader = Files.newBufferedReader(Paths.get(ridesFilePath));
		} catch (IOException | InvalidPathException exception) {
			return -1;
		}

		DateTimeFormatter format = DateTimeFormatter.ofPattern("MM/dd/uuuu HH:mm")
				.withResolverStyle(ResolverStyle.STRICT);

		int loaded = 0;
		try (BufferedReader reader = openedReader) {
			String line;
			while ((line = reader.readLine()) != null) {
				String[] fields = line.split(",", -1);
				if (fields.length != 7) {
					continue;
				}

				try {
					if (loadRideRow(fields, format)) {
						loaded++;
					}
				} catch (IllegalArgumentException | DateTimeParseException exception) {
					continue;
				}
			}
		} catch (IOException exception) {
			return loaded;
		}

		return loaded;
	}

	@Override
	public int schedulePrivateRide(String pickupLocation, String dropoffLocation, ITimeSlot timeSlot, int riderId,
			int driverId) {
		if (!validRideDetails(pickupLocation, dropoffLocation, timeSlot)) {
			return -1;
		}

		IRider rider = searchRiderById(riderId);
		IDriver driver = searchDriverById(driverId);

		if (rider == null || driver == null || rider.getSchedule().findKey(timeSlot)
				|| driver.getSchedule().findKey(timeSlot)) {
			return -1;
		}

		IRide ride = new PrivateRide(nextRideId, pickupLocation, dropoffLocation, timeSlot, rider, driver);

		rider.getSchedule().insert(timeSlot, ride);
		return registerRide(ride);
	}

	@Override
	public int scheduleSharedRide(String pickupLocation, String dropoffLocation, ITimeSlot timeSlot, int[] riderIds,
			int driverId) {
		if (!validRideDetails(pickupLocation, dropoffLocation, timeSlot) || riderIds == null || riderIds.length < 2) {
			return -1;
		}

		IDriver driver = searchDriverById(driverId);
		if (driver == null || driver.getSchedule().findKey(timeSlot)) {
			return -1;
		}

		ISharedRide ride = new SharedRide(nextRideId, pickupLocation, dropoffLocation, timeSlot, driver);

		IRider[] riders = new IRider[riderIds.length];
		for (int i = 0; i < riderIds.length; i++) {
			IRider rider = searchRiderById(riderIds[i]);
			if (rider == null || rider.getSchedule().findKey(timeSlot) || !ride.addParticipant(rider)) {
				return -1;
			}

			riders[i] = rider;
		}

		for (IRider rider : riders) {
			rider.getSchedule().insert(timeSlot, ride);
		}

		return registerRide(ride);
	}

	@Override
	public boolean cancelRide(int rideId) {
		if (!ridesById.findKey(rideId)) {
			return false;
		}

		IRide ride = ridesById.retrieve();
		ITimeSlot slot = ride.getTimeSlot();
		ride.getDriver().getSchedule().removeKey(slot);

		if (ride instanceof IPrivateRide) {
			IRider rider = ((IPrivateRide) ride).getRider();
			rider.getSchedule().removeKey(slot);
		} else if (ride instanceof ISharedRide) {
			LinkedList<IRider> participants = ((ISharedRide) ride).getParticipants();
			if (!participants.empty()) {
				participants.findFirst();
				while (true) {
					participants.retrieve().getSchedule().removeKey(slot);
					if (participants.last()) {
						break;
					}
					participants.findNext();
				}
			}
		}

		removeRideFromGroup(ridesByPickupLocation, ride.getPickupLocation(), rideId);
		removeRideFromGroup(ridesByPickupTime, slot.getStart(), rideId);
		ridesById.removeKey(rideId);
		return true;
	}

	@Override
	public LinkedList<IRide> searchRidesByRiderName(String riderName) {
		if (riderName == null) {
			return new LinkedList<>();
		}

		LinkedList<IRider> riders = searchRidersByName(riderName);
		if (riders.empty()) {
			return new LinkedList<>();
		}

		IBST<Integer, IRide> matches = new BST<>();
		riders.findFirst();

		while (true) {
			LinkedList<IRide> schedule = riders.retrieve().getSchedule().inOrder();

			if (!schedule.empty()) {
				schedule.findFirst();
				while (true) {
					IRide ride = schedule.retrieve();
					matches.insert(ride.getRideId(), ride);
					if (schedule.last()) {
						break;
					}
					schedule.findNext();
				}
			}

			if (riders.last()) {
				break;
			}
			riders.findNext();
		}

		return matches.inOrder();
	}

	@Override
	public LinkedList<IRider> getSharedRideParticipants(int rideId) {
		if (ridesById.findKey(rideId)) {
			IRide ride = ridesById.retrieve();
			if (ride instanceof ISharedRide) {
				return ((ISharedRide) ride).getParticipants();
			}
		}

		return new LinkedList<>();
	}

	@Override
	public LinkedList<IRide> getAllRidesAlphabetically() {
		return flattenRideGroups(ridesByPickupLocation.inOrder());
	}

	@Override
	public LinkedList<IRide> searchRidesByPickupTimeRange(IDateTime from, IDateTime to) {
		if (from == null || to == null || from.compareTo(to) > 0) {
			return new LinkedList<>();
		}

		return flattenRideGroups(ridesByPickupTime.rangeSearch(from, to));
	}

	private boolean loadRideRow(String[] fields, DateTimeFormatter format) {
		String type = fields[0].trim();
		String pickup = fields[1].trim();
		IDateTime start = parseRideDateTime(fields[2], format);
		IDateTime end = parseRideDateTime(fields[3], format);
		ITimeSlot slot = new TimeSlot(start, end);
		String dropoff = fields[4].trim();
		int driverId = Integer.parseInt(fields[5].trim());
		String[] riderFields = fields[6].split(";", -1);

		if ("PRIVATE".equals(type) && riderFields.length == 1) {
			int riderId = Integer.parseInt(riderFields[0].trim());
			return schedulePrivateRide(pickup, dropoff, slot, riderId, driverId) != -1;
		}

		if ("SHARED".equals(type)) {
			int[] riderIds = new int[riderFields.length];
			for (int i = 0; i < riderFields.length; i++) {
				riderIds[i] = Integer.parseInt(riderFields[i].trim());
			}

			return scheduleSharedRide(pickup, dropoff, slot, riderIds, driverId) != -1;
		}

		return false;
	}

	private IDateTime parseRideDateTime(String text, DateTimeFormatter format) {
		LocalDateTime date = LocalDateTime.parse(text.trim(), format);
		return new DateTime(date.getYear(), date.getMonthValue(), date.getDayOfMonth(), date.getHour(),
				date.getMinute());
	}

	private boolean validRideDetails(String pickup, String dropoff, ITimeSlot slot) {
		return pickup != null && !pickup.trim().isEmpty() && dropoff != null && !dropoff.trim().isEmpty()
				&& slot != null && slot.getStart() != null && slot.getEnd() != null
				&& slot.getStart().compareTo(slot.getEnd()) < 0;
	}

	private int registerRide(IRide ride) {
		int rideId = ride.getRideId();
		ITimeSlot slot = ride.getTimeSlot();

		ridesById.insert(rideId, ride);
		insertRideInGroup(ridesByPickupLocation, ride.getPickupLocation(), ride);
		insertRideInGroup(ridesByPickupTime, slot.getStart(), ride);
		ride.getDriver().getSchedule().insert(slot, ride);

		nextRideId++;
		return rideId;
	}

	private <K extends Comparable<K>> void insertRideInGroup(IBST<K, IBST<Integer, IRide>> index, K key, IRide ride) {
		if (index.findKey(key)) {
			index.retrieve().insert(ride.getRideId(), ride);
		} else {
			IBST<Integer, IRide> group = new BST<>();
			group.insert(ride.getRideId(), ride);
			index.insert(key, group);
		}
	}

	private <K extends Comparable<K>> void removeRideFromGroup(IBST<K, IBST<Integer, IRide>> index, K key, int rideId) {
		if (index.findKey(key)) {
			IBST<Integer, IRide> group = index.retrieve();
			group.removeKey(rideId);
			if (group.empty()) {
				index.removeKey(key);
			}
		}
	}

	private LinkedList<IRide> flattenRideGroups(LinkedList<IBST<Integer, IRide>> groups) {
		LinkedList<IRide> result = new LinkedList<>();
		if (groups.empty()) {
			return result;
		}

		groups.findFirst();
		while (true) {
			LinkedList<IRide> rides = groups.retrieve().inOrder();

			if (!rides.empty()) {
				rides.findFirst();
				while (true) {
					result.insert(rides.retrieve());
					if (rides.last()) {
						break;
					}
					rides.findNext();
				}
			}

			if (groups.last()) {
				break;
			}
			groups.findNext();
		}

		return result;
	}
}
