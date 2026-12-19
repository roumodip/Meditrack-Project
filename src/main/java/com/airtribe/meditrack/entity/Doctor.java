package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;
import java.math.BigDecimal;

/** A doctor and the current price of a consultation. */
public final class Doctor extends Person {
    private Specialization specialization;
    private BigDecimal fee;

    public Doctor(long id, String name, int age, Specialization specialization, BigDecimal fee, Contact contact) {
        super(id, name, age, contact);
        setSpecialization(specialization);
        setFee(fee);
    }

    public Doctor(Doctor source) {
        this(source.getId(), source.getName(), source.getAge(), source.specialization, source.fee,
                source.getContact());
    }

    public Specialization getSpecialization() {
        return specialization;
    }

    public void setSpecialization(Specialization specialization) {
        this.specialization = Validator.required(specialization, "Specialization");
    }

    public BigDecimal getFee() {
        return fee;
    }

    public void setFee(BigDecimal fee) {
        this.fee = Validator.money(fee);
    }

    @Override
    public String describe() {
        return super.describe() + " | " + specialization + " | INR " + fee.toPlainString();
    }
}
