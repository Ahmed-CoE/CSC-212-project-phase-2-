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
		((BST<Integer, IRide>) ridesById).balance();
		((BST<String, IBST<Integer, IRide>>) ridesByPickupLocation).balance();
		((BST<IDateTime, IBST<Integer, IRide>>) ridesByPickupTime).balance();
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

	

@Override
public int loadRidersFromCSV(String ridersFilePath) {

    if (ridersFilePath == null) {
        return -1;
    }

    BufferedReader openedReader;

    try {
        openedReader = Files.newBufferedReader(Paths.get(ridersFilePath));
    }
    catch (IOException | InvalidPathException exception) {
        return -1;
    }

    int loaded = 0;

    try (BufferedReader reader = openedReader) {

        String line;

        while ((line = reader.readLine()) != null) {

            String[] fields = line.split(",", -1);

            if (fields.length != 5) {
                continue;
            }

            try {
                int riderId = Integer.parseInt(fields[0].trim());
                String name = fields[1].trim();
                String email = fields[2].trim();
                String phoneNumber = fields[3].trim();
                String homeCity = fields[4].trim();

                IRider rider =
                        new Rider(riderId, name, email,
                                phoneNumber, homeCity);

                if (addRider(rider)) {
                    loaded++;
                }
            }
            catch (IllegalArgumentException exception) {
                continue;
            }
        }
    }
    catch (IOException exception) {
        return loaded;
    }
	 ((BST<Integer, IRider>) ridersById).balance();
    ((BST<String, IBST<Integer, IRider>>) ridersByName).balance();
    ((BST<String, IBST<Integer, IRider>>) ridersByHomeCity).balance();
    return loaded;
}


@Override
public boolean addRider(IRider rider) {

    if (rider == null) {
        return false;
    }

    int riderId = rider.getId();

    if (ridersById.findKey(riderId)) {
        return false;
    }

    ridersById.insert(riderId, rider);

    insertRiderInGroup(
            ridersByName,
            rider.getName(),
            rider);

    insertRiderInGroup(
            ridersByHomeCity,
            rider.getHomeCity(),
            rider);

    return true;
}


@Override
public IRider searchRiderById(int riderId) {

    if (!ridersById.findKey(riderId)) {
        return null;
    }

    return ridersById.retrieve();
}


@Override
public LinkedList<IRider> searchRidersByName(String fullName) {

    if (fullName == null ||
            !ridersByName.findKey(fullName)) {

        return new LinkedList<>();
    }

    return ridersByName.retrieve().inOrder();
}


@Override
public LinkedList<IRider> searchRidersByHomeCity(String homeCity) {

    if (homeCity == null ||
            !ridersByHomeCity.findKey(homeCity)) {

        return new LinkedList<>();
    }

    return ridersByHomeCity.retrieve().inOrder();
}


@Override
public LinkedList<IRider> getAllRiders() {

    return ridersById.inOrder();
}


@Override
public boolean removeRider(int riderId) {

    IRider rider = searchRiderById(riderId);

    if (rider == null) {
        return false;
    }

    LinkedList<IRide> rides =
            rider.getSchedule().inOrder();

    if (!rides.empty()) {

        rides.findFirst();

        while (true) {

            IRide ride = rides.retrieve();
            ITimeSlot slot = ride.getTimeSlot();

            if (ride instanceof IPrivateRide) {

                cancelRide(ride.getRideId());
            }

            else if (ride instanceof ISharedRide) {

                ISharedRide sharedRide =
                        (ISharedRide) ride;

                sharedRide.removeParticipantById(riderId);

                rider.getSchedule().removeKey(slot);

                if (sharedRide.isEmpty()) {
                    cancelRide(ride.getRideId());
                }
            }

            if (rides.last()) {
                break;
            }

            rides.findNext();
        }
    }

    removeRiderFromGroup(
            ridersByName,
            rider.getName(),
            riderId);

    removeRiderFromGroup(
            ridersByHomeCity,
            rider.getHomeCity(),
            riderId);

    return ridersById.removeKey(riderId);
}


@Override
public LinkedList<IRide> searchRidesByPickupLocation(
        String pickupLocation) {

    if (pickupLocation == null ||
            !ridesByPickupLocation.findKey(pickupLocation)) {

        return new LinkedList<>();
    }

    return ridesByPickupLocation.retrieve().inOrder();
}


@Override
public LinkedList<IDriver> searchDriversByVehicleType(
        VehicleType vehicleType) {

    if (vehicleType == null ||
            !driversByVehicleType.findKey(vehicleType)) {

        return new LinkedList<>();
    }

    return driversByVehicleType.retrieve().inOrder();
}



private <K extends Comparable<K>>
void insertRiderInGroup(
        IBST<K, IBST<Integer, IRider>> index,
        K key,
        IRider rider) {

    if (index.findKey(key)) {

        index.retrieve().insert(
                rider.getId(),
                rider);
    }

    else {

        IBST<Integer, IRider> group =
                new BST<>();

        group.insert(
                rider.getId(),
                rider);

        index.insert(
                key,
                group);
    }
}


private <K extends Comparable<K>>
void removeRiderFromGroup(
        IBST<K, IBST<Integer, IRider>> index,
        K key,
        int riderId) {

    if (index.findKey(key)) {

        IBST<Integer, IRider> group =
                index.retrieve();

        group.removeKey(riderId);

	
        if (group.empty()) {
            index.removeKey(key);
        }}
    }

	public int loadDriversFromCSV(String driversFilePath) {
	    int count = 0;

	    try (BufferedReader br = new BufferedReader(new FileReader(driversFilePath))) {
	        String line;

	        while ((line = br.readLine()) != null) {
	            try {
	                String[] data = line.split(",");

	                int id = Integer.parseInt(data[0].trim());
	                String name = data[1].trim();
	                String phone = data[2].trim();
	                String plate = data[3].trim();
	                VehicleType type = VehicleType.valueOf(data[4].trim());

	                IDriver driver = new Driver(id, name, phone, plate, type);

	                if (addDriver(driver)) {
	                    count++;
	                }

	            } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
	                // Skip invalid records
	            }
	        }

	    } catch (IOException e) {
	        return -1;
	    }
  			((BST<Integer, IDriver>) driversById).balance();
		    ((BST<String, IDriver>) driversByPlate).balance();
		    ((BST<VehicleType, IBST<Integer, IDriver>>) driversByVehicleType).balance();
	    return count;
	}
	
	
	public boolean addDriver(IDriver driver) {

	    if (driver == null)
	        return false;

	    // Check if driver ID already exists
	    if (driversById.findKey(driver.getId()))
	        return false;

	    // Check if vehicle plate already exists
	    if (driversByPlate.findKey(driver.getVehiclePlate()))
	        return false;

	    // Insert driver into ID index
	    driversById.insert(driver.getId(), driver);

	    // Insert driver into Plate index
	    driversByPlate.insert(driver.getVehiclePlate(), driver);

	    // Insert driver into Vehicle Type index
	    VehicleType type = driver.getVehicleType();

	    if (driversByVehicleType.findKey(type)) {

	        IBST<Integer, IDriver> innerTree =
	                driversByVehicleType.retrieve();

	        innerTree.insert(driver.getId(), driver);

	    } else {

	        IBST<Integer, IDriver> innerTree = new BST<>();

	        innerTree.insert(driver.getId(), driver);

	        driversByVehicleType.insert(type, innerTree);
	    }

	    return true;
	}
	
	
	public IDriver searchDriverById(int driverId) {

	    if (driversById.findKey(driverId)) {
	        return driversById.retrieve();
	    }

	    return null;
	}
	
	
	public LinkedList<IDriver> getAllDrivers() {
	    return driversById.inOrder();
	}
	
	
	public boolean removeDriver(int driverId) {

	    // Check if driver exists
	    if (!driversById.findKey(driverId)) {
	        return false;
	    }

	    IDriver driver = driversById.retrieve();

	    // Get all driver's rides
	    LinkedList<IRide> rides = driver.getSchedule().inOrder();

	    // Cancel all driver's rides
	    if (!rides.empty()) {
	        rides.findFirst();

	        while (true) {
	            int rideId = rides.retrieve().getRideId();

	            cancelRide(rideId);

	            if (rides.last()) {
	                break;
	            }

	            rides.findNext();
	        }
	    }

	    // Remove driver from ID index
	    driversById.removeKey(driverId);

	    // Remove driver from Plate index
	    driversByPlate.removeKey(driver.getVehiclePlate());

	    // Remove driver from Vehicle Type index
	    VehicleType type = driver.getVehicleType();

	    if (driversByVehicleType.findKey(type)) {

	        IBST<Integer, IDriver> innerTree =
	                driversByVehicleType.retrieve();

	        innerTree.removeKey(driverId);

	        if (innerTree.empty()) {
	            driversByVehicleType.removeKey(type);
	        }
	    }

	    return true;
	}
	
	
	public LinkedList<IDriver> findAvailableDrivers(ITimeSlot timeSlot, VehicleType vehicleType) {
	    LinkedList<IDriver> availableDrivers = new LinkedList<>();

	    if (!driversByVehicleType.findKey(vehicleType)) {
	        return availableDrivers;
	    }

	    IBST<Integer, IDriver> innerTree = driversByVehicleType.retrieve();
	    LinkedList<IDriver> drivers = innerTree.inOrder();

	    if (!drivers.empty()) {
	        drivers.findFirst();

	        while (true) {
	            IDriver driver = drivers.retrieve();

	            if (!driver.getSchedule().findKey(timeSlot)) {
	                availableDrivers.insert(driver);
	            }

	            if (drivers.last()) {
	                break;
	            }

	            drivers.findNext();
	        }
	    }

	    return availableDrivers;
	}
	
	
	public int nbKeyCompRiderById(int riderId) {
	    return ridersById.nbKeyComp(riderId);
	}
	
	
	public int indexSize(IndexName index) {

	    switch (index) {
	        case RIDERS_BY_ID:
	            return ridersById.size();

	        case RIDERS_BY_NAME:
	            return ridersByName.size();

	        case RIDERS_BY_HOME_CITY:
	            return ridersByHomeCity.size();

	        case DRIVERS_BY_ID:
	            return driversById.size();

	        case DRIVERS_BY_PLATE:
	            return driversByPlate.size();

	        case DRIVERS_BY_VEHICLE_TYPE:
	            return driversByVehicleType.size();

	        case RIDES_BY_ID:
	            return ridesById.size();

	        case RIDES_BY_PICKUP_LOCATION:
	            return ridesByPickupLocation.size();

	        case RIDES_BY_PICKUP_TIME:
	            return ridesByPickupTime.size();

	        default:
	            return 0;
	    }
	}
	
	
	public int indexHeight(IndexName index) {

	    switch (index) {
	        case RIDERS_BY_ID:
	            return ridersById.height();

	        case RIDERS_BY_NAME:
	            return ridersByName.height();

	        case RIDERS_BY_HOME_CITY:
	            return ridersByHomeCity.height();

	        case DRIVERS_BY_ID:
	            return driversById.height();

	        case DRIVERS_BY_PLATE:
	            return driversByPlate.height();

	        case DRIVERS_BY_VEHICLE_TYPE:
	            return driversByVehicleType.height();

	        case RIDES_BY_ID:
	            return ridesById.height();

	        case RIDES_BY_PICKUP_LOCATION:
	            return ridesByPickupLocation.height();

	        case RIDES_BY_PICKUP_TIME:
	            return ridesByPickupTime.height();

	        default:
	            return 0;
	    }
	
	
	
	
	
}

	
}
