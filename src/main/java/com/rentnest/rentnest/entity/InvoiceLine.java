package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.InvoiceLineType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "invoice_lines")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceLine extends CompanyEntity {
    @Setter(AccessLevel.NONE)
    private Long invoiceId;
    @Setter(AccessLevel.NONE)
    @Enumerated(EnumType.STRING)
    private InvoiceLineType type;
    private String description;
    private BigDecimal amount;

    public InvoiceLine(Invoice invoice, InvoiceLineType type, String description, BigDecimal amount) {
        super(invoice.getCompanyId());
        this.invoiceId = invoice.getId();
        this.type = type;
        this.description = description;
        this.amount = amount;
    }
}
