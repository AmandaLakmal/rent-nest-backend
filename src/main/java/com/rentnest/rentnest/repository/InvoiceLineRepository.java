package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.InvoiceLine;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceLineRepository extends JpaRepository<InvoiceLine, Long> {
    /** Use only with invoices that were already checked. */
    List<InvoiceLine> findByInvoiceIdInOrderById(Collection<Long> invoiceIds);
}
