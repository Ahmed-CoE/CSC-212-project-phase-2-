package phase2;

public class Driver extends Person implements IDriver{
	
	private String vehiclePlate;
	private VehicleType vehicleType;
	
	public Driver(int id, String name, String phoneNumber,String vehiclePlate, VehicleType vehicleType) {
		super(id, name, phoneNumber);
		if (!isValidVehiclePlate(vehiclePlate)) {
		    throw new IllegalArgumentException();
		}
		this.vehiclePlate = vehiclePlate;
		this.vehicleType = vehicleType;
}
	
	//helper method
	private boolean isValidVehiclePlate(String vehiclePlate) {
		  if (vehiclePlate == null || vehiclePlate.length() != 7) {
		        return false;
		    }

		    // Check the first 3 characters it should be letters (A-Z)
		    for (int i = 0; i < 3; i++) {
		        if (vehiclePlate.charAt(i) < 65 || vehiclePlate.charAt(i) > 90) {
		            return false;
		        }
		    }

		    // Check the last 4 characters it should be numbers(0-9)
		    for (int i = 3; i < 7; i++) {
		        if (vehiclePlate.charAt(i) < 48 || vehiclePlate.charAt(i) > 57) {
		            return false;
		        }
		    }

		    return true;
		}

	}
	
	@Override
	public String getVehiclePlate() {
	    return vehiclePlate;
	}
	
	@Override
	public VehicleType getVehicleType() {
	    return vehicleType;
	}
	
	@Override
	public int compareTo(IDriver other) {
	    return Integer.compare(this.getId(), other.getId());
	}
	
	
}