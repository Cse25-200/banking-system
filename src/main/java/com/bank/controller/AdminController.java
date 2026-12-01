package com.bank.controller;

import com.bank.dao.BankRepository;
import com.bank.dao.DataAccessException;
import com.bank.model.Account;
import com.bank.model.BankAdministrator;
import com.bank.model.ChequeAccount;
import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.SavingsAccount;
import com.bank.view.AdminView;

import javafx.stage.Stage;

/** Handles everything the administrator does on the admin screen. */
public class AdminController {
    private final Stage stage;
    private final BankAdministrator admin;
    private final BankRepository repository;
    private final Runnable onLogout;
    private final AdminView view = new AdminView();

    public AdminController(Stage stage, BankAdministrator admin, BankRepository repository,
                           Runnable onLogout) {
        this.stage = stage;
        this.admin = admin;
        this.repository = repository;
        this.onLogout = onLogout;

        view.setWelcome("Administrator " + admin.getUsername());
        view.setCustomers(admin.getCustomers());

        view.setOnRegister(this::handleRegister);
        view.setOnOpenAccount(this::handleOpenAccount);
        view.setOnRunInterest(this::handleRunInterest);
        view.setOnLogout(this::handleLogout);
    }

    public void show() {
        Screens.show(stage, view.getRoot(), 900, 620);
    }

    /** Next free user ID: one more than the highest ID in use. */
    private int nextUserId() {
        int max = admin.getUserId();
        for (Customer c : admin.getCustomers()) {
            max = Math.max(max, c.getUserId());
        }
        return max + 1;
    }

        private void handleRegister() {
        try {
            int id = nextUserId();
            Customer customer;
            if ("Individual".equals(view.getCustomerType())) {
                customer = new IndividualCustomer(id, view.getUsername(),
                        view.getPassword(), view.getCustomerId(), view.getAddress(),
                        view.getPhone(), view.getEmail(), view.getFirstName(),
                        view.getSurname(), view.getIdNumber(), view.isEmployed());
            } else {
                customer = new CompanyCustomer(id, view.getUsername(),
                        view.getPassword(), view.getCustomerId(), view.getAddress(),
                        view.getPhone(), view.getEmail(), view.getCompanyName(),
                        view.getRegistrationNumber());
            }

            for (Customer existing : admin.getCustomers()) {
                if (existing.getCustomerId().equals(customer.getCustomerId())
                        || existing.getUsername().equals(customer.getUsername())) {
                    throw new IllegalArgumentException(
                            "Customer ID or username already in use: " + customer.getCustomerId());
                }
            }

            repository.saveCustomer(customer);   // database first
            admin.registerCustomer(customer);    // then memory (cannot fail now)

            view.setCustomers(admin.getCustomers());
            view.clearRegisterForm();
            view.showMessage("Customer registered: " + customer.getDisplayName(), false);
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage(), true);
        } catch (DataAccessException e) {
            view.showMessage("Could not save to the database: " + e.getMessage(), true);
        }
    }

    private void handleOpenAccount() {
        Customer customer = view.getSelectedCustomer();
        if (customer == null) {
            view.showMessage("Choose a customer first", true);
            return;
        }

        String type = view.getAccountType();
        String number = view.getAccountNumber();
        String branch = view.getBranch();
        try {
            Account account;
            if ("Savings".equals(type)) {
                account = new SavingsAccount(number, branch, customer);
            } else if ("Investment".equals(type)) {
                double deposit = Double.parseDouble(view.getOpeningDeposit().trim());
                account = new InvestmentAccount(number, branch, customer, deposit);
            } else {
                if (!(customer instanceof IndividualCustomer individual)) {
                    throw new IllegalArgumentException(
                            "Cheque accounts are only for individual customers");
                }
                account = new ChequeAccount(number, branch, individual,
                        view.getEmployerName(), view.getEmployerAddress());
            }

            for (Customer c : admin.getCustomers()) {
                if (c.getAccount(account.getAccountNumber()) != null) {
                    throw new IllegalArgumentException(
                            "Account number already exists: " + account.getAccountNumber());
                }
            }

            repository.saveAccount(account);        // database first
            admin.openAccount(customer, account);   // then memory

            view.setCustomers(admin.getCustomers());
            view.clearAccountForm();
            view.showMessage(type + " account " + account.getAccountNumber()
                    + " opened for " + customer.getDisplayName(), false);
        } catch (NumberFormatException e) {
            view.showMessage("Enter a valid opening deposit, e.g. 500.00", true);
        } catch (IllegalArgumentException e) {
            view.showMessage(e.getMessage(), true);
        } catch (DataAccessException e) {
            view.showMessage("Could not save to the database: " + e.getMessage(), true);
        }
    }

    private void handleRunInterest() {
        admin.runMonthlyInterest();
        try {
            repository.updateAllAccounts(admin.getCustomers());
            view.refresh();
            view.showMessage("Monthly interest paid on all Savings and Investment accounts", false);
        } catch (DataAccessException e) {
            view.refresh();
            view.showMessage("Interest paid on screen but NOT saved: " + e.getMessage(), true);
        }
    }

    private void handleLogout() {
        admin.logout();
        onLogout.run();
    }
}