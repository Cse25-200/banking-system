package com.bank.dao;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bank.model.BankAdministrator;
import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;

class UserDaoTest {
    private CustomerDAO customers;
    private AdministratorDAO admins;

    @BeforeEach
    void setUp() {
        Database db = new Database("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        db.createTables();
        customers = new CustomerDAO(db);
        admins = new AdministratorDAO(db);
    }

    private IndividualCustomer thabo() {
        return new IndividualCustomer(2, "thabo", "pass123", "C001", "Plot 12, Gaborone",
                "71234567", "thabo@mail.com", "Thabo", "Molefe", "123456789", true);
    }

    private CompanyCustomer acme() {
        return new CompanyCustomer(3, "acme", "acme123", "C002", "Plot 5, Gaborone",
                "3900000", "info@acme.co.bw", "Acme Ltd", "BW000123");
    }

    @Test
    void individualCustomerSurvivesSaveAndLoad() {
        customers.save(thabo());
        Customer loaded = customers.findById("C001");

        assertTrue(loaded instanceof IndividualCustomer);
        IndividualCustomer individual = (IndividualCustomer) loaded;
        assertEquals("Thabo Molefe", individual.getDisplayName());
        assertEquals("123456789", individual.getIdNumber());
        assertTrue(individual.isEmployed());
        assertEquals("Plot 12, Gaborone", individual.getAddress());
        // the stored hash still works as a password check
        assertTrue(individual.login("thabo", "pass123"));
        assertFalse(individual.login("thabo", "wrong"));
    }

    @Test
    void companyCustomerSurvivesSaveAndLoad() {
        customers.save(acme());
        Customer loaded = customers.findById("C002");

        assertTrue(loaded instanceof CompanyCustomer);
        assertEquals("Acme Ltd", loaded.getDisplayName());
        assertEquals("BW000123", ((CompanyCustomer) loaded).getRegistrationNumber());
    }

    @Test
    void findAllAndFindByUsername() {
        customers.save(thabo());
        customers.save(acme());

        assertEquals(2, customers.findAll().size());
        assertEquals("C002", customers.findByUsername("acme").getCustomerId());
    }

    @Test
    void unknownCustomerReturnsNull() {
        assertNull(customers.findById("NOPE"));
        assertNull(customers.findByUsername("nobody"));
    }

    @Test
    void updateChangesContactDetailsAndEmployment() {
        IndividualCustomer t = thabo();
        customers.save(t);

        t.setAddress("Plot 99, Maun");
        t.setEmployed(false);
        assertTrue(customers.update(t));

        IndividualCustomer reloaded = (IndividualCustomer) customers.findById("C001");
        assertEquals("Plot 99, Maun", reloaded.getAddress());
        assertFalse(reloaded.isEmployed());
    }

    @Test
    void deleteRemovesCustomerAndLogin() {
        customers.save(thabo());
        assertTrue(customers.delete("C001"));
        assertNull(customers.findById("C001"));
        assertFalse(customers.delete("C001"));   // already gone

        customers.save(thabo());   // the username and user ID are free again
        assertNotNull(customers.findById("C001"));
    }

    @Test
    void duplicateUsernameIsRejectedAndNothingIsHalfSaved() {
        customers.save(thabo());
        Customer clash = new IndividualCustomer(9, "thabo", "other", "C009", "Plot 1",
                "1", "a@b.com", "Other", "Person", "1", false);

        assertThrows(DataAccessException.class, () -> customers.save(clash));
        assertNull(customers.findById("C009"));
        assertEquals(1, customers.findAll().size());
    }

    @Test
    void administratorSurvivesSaveAndLoad() {
        admins.save(new BankAdministrator(1, "admin", "admin123", "S001"));
        BankAdministrator loaded = admins.findByUsername("admin");

        assertEquals("S001", loaded.getStaffId());
        assertTrue(loaded.login("admin", "admin123"));
        assertNotNull(admins.findFirst());
        assertNull(admins.findByUsername("nobody"));
    }
}