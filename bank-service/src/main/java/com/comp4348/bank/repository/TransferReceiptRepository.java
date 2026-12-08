package com.comp4348.bank.repository;
import com.comp4348.bank.domain.TransferReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TransferReceiptRepository extends JpaRepository<TransferReceipt, String> { }
