package com.comp4348.bank.config;

import com.comp4348.bank.domain.Account;
import com.comp4348.bank.repository.AccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

// Seeds demo accounts. account IDs here must line up with whatever B wires
// AppUser (store-app) -> Bank account id to be.
@Component
public class DemoDataInitializer implements CommandLineRunner {

    private final AccountRepository accountRepository;

    public DemoDataInitializer(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void run(String... args) {
        if (accountRepository.count() == 0) {
            // $1000 couldn't afford any product in the real catalog (V7
            // migration: $1200-$1550 per watch) -- every order failed
            // payment and auto-cancelled. Bumped so a happy-path purchase
            // is actually demoable.
            accountRepository.save(new Account("customer-1", BigDecimal.valueOf(10000)));
            accountRepository.save(new Account("store", BigDecimal.ZERO));
        }
    }
}
