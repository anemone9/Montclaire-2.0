package com.comp4348.store.paymentdispatch.repository;
import com.comp4348.store.paymentdispatch.domain.EmailOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface EmailOutboxRepository extends JpaRepository<EmailOutbox,String> {
    List<EmailOutbox> findTop20ByPublishedFalseOrderByEventKeyAsc();
}
