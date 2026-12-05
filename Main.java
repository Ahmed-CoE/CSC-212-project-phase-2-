import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Scanner;


public class Main {

	private static final Scanner input = new Scanner(System.in);
	private static final RideSharingSystem system = new RideSharingSystem();

	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("MM/dd/uuuu HH:mm")
			.withResolverStyle(ResolverStyle.STRICT);

	public static void main(String[] args) {

		String ridersFile = "riders_100.csv";
		String driversFile = "drivers_30.csv";
		String ridesFile = "rides_40.csv";

		if (args.length == 3) {
			ridersFile = args[0];
			driversFile = args[1];
			ridesFile = args[2];
		}

		System.out.println("Riders loaded: " + loadedText(system.loadRidersFromCSV(ridersFile)));
		System.out.println("Drivers loaded: " + loadedText(system.loadDriversFromCSV(driversFile)));
		System.out.println("Rides loaded: " + loadedText(system.loadRidesFromCSV(ridesFile)));

		int choice = -1;
		try {
			while (choice != 0) {
				printMenu();
				choice = readInt("Enter your choice: ");
				System.out.println();
				handle(choice);
			}
		} catch (java.util.NoSuchElementException e) {

		}
		System.out.println("Goodbye.");
	}

	//  menu

	private static void printMenu() {
		System.out.println();
		System.out.println("1. List all riders.");
		System.out.println("2. Search for a rider by ID, and show the number of key comparisons the search made.");
		System.out.println("3. Search for riders by home city.");
		System.out.println("4. List all rides alphabetically by pickup location.");
		System.out.println("5. Show the schedule of a rider or a driver, in time order.");
		System.out.println("6. Show the size, the height, and the smallest possible height of each of the nine indexes.");
		System.out.println("7. Add a rider.");
		System.out.println("8. List the rides whose pickup time falls in a given range.");
		System.out.println("9. Find the available drivers of a given vehicle type for a given time slot.");
		System.out.println("10. Add a ride.");
		System.out.println("11. Cancel a ride.");
		System.out.println("12. Remove a rider (and cascade to their rides).");
		System.out.println("0. Exit the program.");
	}

	//  user chose.
	private static void handle(int choice) {
		switch (choice) {
		case 1:
			printList(system.getAllRiders());
			break;
		case 2:
			searchRiderById();
			break;
		case 3:
			printList(system.searchRidersByHomeCity(readLine("Home city: ")));
			break;
		case 4:
			printList(system.getAllRidesAlphabetically());
			break;
		case 5:
			showSchedule();
			break;
		case 6:
			showIndexStatistics();
			break;
		case 7:
			addRider();
			break;
		case 8:
			rangeOfRides();
			break;
		case 9:
			availableDrivers();
			break;
		case 10:
			addRide();
			break;
		case 11:
			cancelRide();
			break;
		case 12:
			removeRider();
			break;
		case 0:
			break;
		default:
			System.out.println("Invalid choice.");
		}
	}

	//  options

	
	private static void searchRiderById() {
		int id = readInt("Rider ID: ");
		IRider rider = system.searchRiderById(id);

		if (rider == null)
			System.out.println("Rider not found.");
		else
			System.out.println(describe(rider));

		System.out.println("Number of key comparisons: " + system.nbKeyCompRiderById(id));
	}

	private static void showSchedule() {
		String who = readLine("Rider or driver (R/D): ").trim().toUpperCase();
		int id = readInt("ID: ");

		IPerson person;
		if (who.equals("R"))
			person = system.searchRiderById(id);
		else if (who.equals("D"))
			person = system.searchDriverById(id);
		else {
			System.out.println("Please answer R or D.");
			return;
		}

		if (person == null) {
			System.out.println("Not found.");
			return;
		}
		printList(person.getSchedule().inOrder());
	}

	private static void showIndexStatistics() {
		System.out.printf("%-26s %6s %8s %10s%n", "Index", "Size", "Height", "Smallest");
		for (IndexName index : IndexName.values()) {
			int size = system.indexSize(index);
			System.out.printf("%-26s %6d %8d %10d%n", index, size, system.indexHeight(index), smallestHeight(size));
		}
	}

	private static int smallestHeight(int n) {
		int height = 0;
		long capacity = 0; 
		while (capacity < n) {
			height++;
			capacity = 2 * capacity + 1;
		}
		return height;
	}

	private static void addRider() {
		int id = readInt("Rider ID: ");
		String name = readLine("Full name: ");
		String email = readLine("Email: ");
		String phone = readLine("Phone number (10 digits): ");
		String city = readLine("Home city: ");

		try {
			IRider rider = new Rider(id, name, email, phone, city);
			if (system.addRider(rider))
				System.out.println("Rider added successfully.");
			else
				System.out.println("Failed: a rider with this ID already exists.");
		} catch (IllegalArgumentException e) {
			System.out.println("Failed: the phone number must be exactly 10 digits.");
		}
	}

	private static void rangeOfRides() {
		IDateTime from = readDateTime("From (MM/DD/YYYY HH:MM): ");
		IDateTime to = readDateTime("To (MM/DD/YYYY HH:MM): ");
		printList(system.searchRidesByPickupTimeRange(from, to));
	}


		private static void availableDrivers() {
		VehicleType type = readVehicleType();
		ITimeSlot slot = readTimeSlot();
		printList(system.findAvailableDrivers(slot, type));
	}

	private static void addRide() {
		String kind = readLine("Private or shared ride (P/S): ").trim().toUpperCase();
		if (!kind.equals("P") && !kind.equals("S")) {
			System.out.println("Please answer P or S.");
			return;
		}

		String pickup = readLine("Pickup location: ");
		String dropoff = readLine("Drop-off location: ");
		ITimeSlot slot = readTimeSlot();
		int driverId = readInt("Driver ID: ");

		int rideId;
		if (kind.equals("P")) {
			int riderId = readInt("Rider ID: ");
			rideId = system.schedulePrivateRide(pickup, dropoff, slot, riderId, driverId);
		} else {
			int[] riderIds = readIntArray("Rider IDs separated by spaces (at least two): ");
			rideId = system.scheduleSharedRide(pickup, dropoff, slot, riderIds, driverId);
		}

		if (rideId == -1)
			System.out.println("Failed: unknown rider or driver, a time conflict, or invalid ride details.");
		else
			System.out.println("Ride added successfully. Ride ID: " + rideId);
	}

	private static void cancelRide() {
		int id = readInt("Ride ID: ");
		if (system.cancelRide(id))
			System.out.println("Ride cancelled.");
		else
			System.out.println("Failed: there is no ride with this ID.");
	}

	private static void removeRider() {
		int id = readInt("Rider ID: ");
		if (system.removeRider(id))
			System.out.println("Rider removed.");
		else
			System.out.println("Failed: there is no rider with this ID.");
	}

	//  output

	private static String loadedText(int loaded) {
		if (loaded == -1)
			return "-1 (the file could not be opened)";
		return String.valueOf(loaded);
	}

	
	private static <T> void printList(LinkedList<T> list) {
		if (list.empty()) {
			System.out.println("No results.");
			return;
		}

		list.findFirst();
		while (true) {
			System.out.println(describe(list.retrieve()));
			if (list.last())
				break;
			list.findNext();
		}
	}

	private static String describe(Object element) {
		if (element instanceof IRider) {
			IRider r = (IRider) element;
			return "Rider ID: " + r.getId() + ", Name: " + r.getName() + ", Email: " + r.getEmail() + ", Phone: "
					+ r.getPhoneNumber() + ", Home city: " + r.getHomeCity();
		}
		if (element instanceof IDriver) {
			IDriver d = (IDriver) element;
			return "Driver ID: " + d.getId() + ", Name: " + d.getName() + ", Phone: " + d.getPhoneNumber()
					+ ", Plate: " + d.getVehiclePlate() + ", Vehicle: " + d.getVehicleType();
		}
		return element.toString();
	}



	private static String readLine(String prompt) {
		System.out.print(prompt);
		return input.nextLine().trim();
	}

	// Asks until the user types a whole number.
	private static int readInt(String prompt) {
		while (true) {
			String text = readLine(prompt);
			try {
				return Integer.parseInt(text);
			} catch (NumberFormatException e) {
				System.out.println("Please enter a whole number.");
			}
		}
	}

	private static int[] readIntArray(String prompt) {
		while (true) {
			String[] parts = readLine(prompt).split("\\s+");
			int[] numbers = new int[parts.length];
			boolean valid = true;

			for (int i = 0; i < parts.length && valid; i++) {
				try {
					numbers[i] = Integer.parseInt(parts[i]);
				} catch (NumberFormatException e) {
					valid = false;
				}
			}

			if (valid)
				return numbers;
			System.out.println("Please enter whole numbers separated by spaces.");
		}
	}

	private static IDateTime readDateTime(String prompt) {
		while (true) {
			String text = readLine(prompt);
			try {
				LocalDateTime d = LocalDateTime.parse(text, FORMAT);
				return new DateTime(d.getYear(), d.getMonthValue(), d.getDayOfMonth(), d.getHour(), d.getMinute());
			} catch (DateTimeParseException e) {
				System.out.println("Invalid date/time. Use MM/DD/YYYY HH:MM, for example 10/28/2026 08:45.");
			}
		}
	}

	private static ITimeSlot readTimeSlot() {
		while (true) {
			IDateTime start = readDateTime("Start (MM/DD/YYYY HH:MM): ");
			IDateTime end = readDateTime("End (MM/DD/YYYY HH:MM): ");
			try {
				return new TimeSlot(start, end);
			} catch (IllegalArgumentException e) {
				System.out.println("The start must be before the end.");
			}
		}
	}

	private static VehicleType readVehicleType() {
		while (true) {
			String text = readLine("Vehicle type (SEDAN, LUXURY_SEDAN, SUV, VAN): ");
			try {
				return VehicleType.valueOf(text.toUpperCase());
			} catch (IllegalArgumentException e) {
				System.out.println("Unknown vehicle type.");
			}
		}
	}
}
