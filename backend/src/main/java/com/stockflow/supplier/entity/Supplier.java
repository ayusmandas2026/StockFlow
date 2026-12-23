package com.stockflow.supplier.entity;

import com.stockflow.common.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "suppliers")
public class Supplier extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    @Column(name = "contact_person", length = 150)
    private String contactPerson;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "address", length = 255)
    private String address;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "postal_code", length = 30)
    private String postalCode;

    @Column(name = "gstin", length = 30)
    private String gstin;

    @Column(name = "payment_terms", length = 150)
    private String paymentTerms;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected Supplier() {
    }

    public Supplier(
            String code,
            String companyName,
            String contactPerson,
            String email,
            String phone,
            String address,
            String city,
            String state,
            String country,
            String postalCode,
            String gstin,
            String paymentTerms,
            boolean active
    ) {
        this.code = code;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.state = state;
        this.country = country;
        this.postalCode = postalCode;
        this.gstin = gstin;
        this.paymentTerms = paymentTerms;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getCountry() {
        return country;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getGstin() {
        return gstin;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public boolean isActive() {
        return active;
    }

    public void updateDetails(
            String code,
            String companyName,
            String contactPerson,
            String email,
            String phone,
            String address,
            String city,
            String state,
            String country,
            String postalCode,
            String gstin,
            String paymentTerms
    ) {
        this.code = code;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.state = state;
        this.country = country;
        this.postalCode = postalCode;
        this.gstin = gstin;
        this.paymentTerms = paymentTerms;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
