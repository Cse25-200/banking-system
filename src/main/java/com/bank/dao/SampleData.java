package com.bank.dao;

import com.bank.model.BankAdministrator;
import com.bank.model.ChequeAccount;
import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.SavingsAccount;

/** The 10 sample customers inserted into a brand-new database. */
public final class SampleData {
    private SampleData() { }

    public static void insert(BankRepository repo) {
        repo.saveAdministrator(new BankAdministrator(1, "admin", "admin123", "S001"));

        IndividualCustomer thabo = person(repo, 2, "thabo", "pass123", "C001",
                "Plot 12, Gaborone", "71234567", "thabo@mail.com",
                "Thabo", "Molefe", "123456789", true);
        savings(repo, thabo, "SAV001", 2000);
        investment(repo, thabo, "INV001", 1000, false);
        cheque(repo, thabo, "CHQ001", "Acme Ltd", "Plot 5, Gaborone", 1500);

        IndividualCustomer lesego = person(repo, 3, "lesego", "pass456", "C002",
                "Plot 45, Francistown", "72345678", "lesego@mail.com",
                "Lesego", "Kgosi", "987654321", true);
        cheque(repo, lesego, "CHQ002", "Debswana", "Orapa", 8000);
        savings(repo, lesego, "SAV002", 3500);

        IndividualCustomer neo = person(repo, 4, "neo", "pass789", "C003",
                "Block 8, Tlokweng", "73456789", "neo@mail.com",
                "Neo", "Sebego", "456123789", false);
        savings(repo, neo, "SAV003", 450);

        IndividualCustomer kabo = person(repo, 5, "kabo", "kabo123", "C004",
                "Plot 7, Maun", "74567890", "kabo@mail.com",
                "Kabo", "Mmusi", "321654987", true);
        cheque(repo, kabo, "CHQ004", "Choppies", "Plot 20, Gaborone", 2600);
        investment(repo, kabo, "INV004", 5000, true);

        IndividualCustomer mpho = person(repo, 6, "mpho", "mpho123", "C005",
                "Ward 3, Palapye", "75678901", "mpho@mail.com",
                "Mpho", "Dube", "654987321", false);
        savings(repo, mpho, "SAV005", 1200);
        investment(repo, mpho, "INV005", 750, false);

        IndividualCustomer boitumelo = person(repo, 7, "boitumelo", "boi123", "C006",
                "Plot 31, Serowe", "76789012", "boitumelo@mail.com",
                "Boitumelo", "Tau", "159753486", true);
        cheque(repo, boitumelo, "CHQ006", "BTC", "Plot 50, Gaborone", 4100);

        IndividualCustomer tshepo = person(repo, 8, "tshepo", "tshe123", "C007",
                "Plot 2, Lobatse", "77890123", "tshepo@mail.com",
                "Tshepo", "Ramotswa", "753159852", true);
        savings(repo, tshepo, "SAV007", 800);
        cheque(repo, tshepo, "CHQ007", "Sefalana", "Plot 9, Gaborone", 1950);

        CompanyCustomer acme = company(repo, 9, "acme", "acme123", "C008",
                "Plot 5, Gaborone", "3900000", "info@acme.co.bw",
                "Acme Ltd", "BW000123");
        savings(repo, acme, "SAV008", 25000);
        investment(repo, acme, "INV008", 10000, false);

        CompanyCustomer kalahari = company(repo, 10, "kalahari", "kal123", "C009",
                "Plot 88, Francistown", "2412345", "info@kalahari.co.bw",
                "Kalahari Traders (Pty) Ltd", "BW000456");
        savings(repo, kalahari, "SAV009", 12000);

        CompanyCustomer okavango = company(repo, 11, "okavango", "oka123", "C010",
                "Riverside, Maun", "6861234", "info@okavango.co.bw",
                "Okavango Tours", "BW000789");
        investment(repo, okavango, "INV010", 3000, false);
        savings(repo, okavango, "SAV010", 900);
    }

    private static IndividualCustomer person(BankRepository repo, int userId, String username,
            String password, String customerId, String address, String phone, String email,
            String firstName, String surname, String idNumber, boolean employed) {
        IndividualCustomer c = new IndividualCustomer(userId, username, password, customerId,
                address, phone, email, firstName, surname, idNumber, employed);
        repo.saveCustomer(c);
        return c;
    }

    private static CompanyCustomer company(BankRepository repo, int userId, String username,
            String password, String customerId, String address, String phone, String email,
            String companyName, String registrationNumber) {
        CompanyCustomer c = new CompanyCustomer(userId, username, password, customerId,
                address, phone, email, companyName, registrationNumber);
        repo.saveCustomer(c);
        return c;
    }

    private static void savings(BankRepository repo, Customer owner, String number, double deposit) {
        SavingsAccount account = new SavingsAccount(number, "Main", owner);
        account.deposit(deposit);
        repo.saveAccount(account);
    }

    private static void investment(BankRepository repo, Customer owner, String number,
            double opening, boolean payInterest) {
        InvestmentAccount account = new InvestmentAccount(number, "Main", owner, opening);
        if (payInterest) account.payInterest();
        repo.saveAccount(account);
    }

    private static void cheque(BankRepository repo, IndividualCustomer owner, String number,
            String employer, String employerAddress, double deposit) {
        ChequeAccount account = new ChequeAccount(number, "Main", owner, employer, employerAddress);
        account.deposit(deposit);
        repo.saveAccount(account);
    }
}