package com.bank.dao;

import java.util.Collection;

import com.bank.model.Account;
import com.bank.model.BankAdministrator;
import com.bank.model.Customer;

/** Loads the whole bank from the database and saves changes back to it. */
public class BankRepository {
    private final AdministratorDAO administrators;
    private final CustomerDAO customers;
    private final AccountDAO accounts;

    public BankRepository(Database database) {
        this.administrators = new AdministratorDAO(database);
        this.customers = new CustomerDAO(database);
        this.accounts = new AccountDAO(database);
    }

    /** True when the database has no administrator yet (a brand-new database). */
    public boolean isEmpty() {
        return administrators.findFirst() == null;
    }

    /** Rebuilds the administrator with every customer and every account attached. */
    public BankAdministrator loadBank() {
        BankAdministrator admin = administrators.findFirst();
        if (admin == null) {
            throw new IllegalStateException("The database has no administrator");
        }
        for (Customer customer : customers.findAll()) {
            admin.registerCustomer(customer);
            accounts.loadAccountsOf(customer);
        }
        return admin;
    }

    public void saveAdministrator(BankAdministrator admin) { administrators.save(admin); }

    public void saveCustomer(Customer customer) { customers.save(customer); }

    public void saveAccount(Account account) { accounts.save(account); }

    /** Stores the account's current balance and any new transactions. */
    public void updateAccount(Account account) { accounts.update(account); }

    /** Stores every account of the given customers (used after the monthly interest run). */
    public void updateAllAccounts(Collection<? extends Customer> customerList) {
        for (Customer customer : customerList) {
            for (Account account : customer.getAccounts()) {
                accounts.update(account);
            }
        }
    }
}