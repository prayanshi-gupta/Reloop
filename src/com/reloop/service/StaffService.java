package com.reloop.service;

import com.reloop.dao.StaffDAO;
import com.reloop.exception.DatabaseException;
import com.reloop.exception.ValidationException;
import com.reloop.model.Staff;

import java.util.List;

/**
 * Service managing station staff members (kiosk personnel).
 * Provides validation and business rules for staff CRUD operations.
 */
public class StaffService {

    private final StaffDAO staffDAO = new StaffDAO();

    public List<Staff> getAllStaff() throws DatabaseException {
        return staffDAO.findAll();
    }

    public List<Staff> getStaffByStation(int stationId) throws DatabaseException {
        return staffDAO.findByStationId(stationId);
    }

    public Staff getStaffById(int id) throws DatabaseException, ValidationException {
        Staff staff = staffDAO.findById(id);
        if (staff == null) {
            throw new ValidationException("Staff member not found: " + id);
        }
        return staff;
    }

    public Staff createStaff(Staff staff) throws DatabaseException, ValidationException {
        if (staff == null) {
            throw new ValidationException("Staff details are required");
        }
        if (staff.getName() == null || staff.getName().trim().isEmpty()) {
            throw new ValidationException("Staff name is required");
        }
        if (staff.getRoleTitle() == null || staff.getRoleTitle().trim().isEmpty()) {
            throw new ValidationException("Role title is required");
        }
        if (staff.getStationId() <= 0) {
            throw new ValidationException("A valid station must be assigned");
        }
        if (staff.getPhone() == null || staff.getPhone().trim().isEmpty()) {
            throw new ValidationException("Phone number is required");
        }
        staff.setName(staff.getName().trim());
        staff.setRoleTitle(staff.getRoleTitle().trim());
        staff.setPhone(staff.getPhone().trim());
        staff.setShiftInfo(staff.getShiftInfo() != null ? staff.getShiftInfo().trim() : "");
        staff.setActive(true);
        staffDAO.create(staff);
        return staff;
    }

    public void updateStaff(int id, String name, String roleTitle, int stationId,
                            String phone, String shiftInfo, boolean active)
            throws DatabaseException, ValidationException {
        Staff existing = staffDAO.findById(id);
        if (existing == null) {
            throw new ValidationException("Staff member not found: " + id);
        }
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Staff name is required");
        }
        if (stationId <= 0) {
            throw new ValidationException("A valid station must be assigned");
        }
        staffDAO.update(id, name.trim(), roleTitle != null ? roleTitle.trim() : "", stationId,
            phone != null ? phone.trim() : "", shiftInfo != null ? shiftInfo.trim() : "", active);
    }

    public void deleteStaff(int id) throws DatabaseException, ValidationException {
        Staff existing = staffDAO.findById(id);
        if (existing == null) {
            throw new ValidationException("Staff member not found: " + id);
        }
        staffDAO.delete(id);
    }
}
