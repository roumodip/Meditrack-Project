package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;

/** Base class for people in the clinic directory. */
public abstract class Person extends MedicalEntity {
    private String name;
    private int age;
    private Contact contact;

    protected Person(long id, String name, int age, Contact contact) {
        super(id);
        setName(name);
        setAge(age);
        setContact(contact);
    }

    public final String getName() {
        return name;
    }

    public final void setName(String name) {
        this.name = Validator.name(name);
    }

    public final int getAge() {
        return age;
    }

    public final void setAge(int age) {
        this.age = Validator.age(age);
    }

    public final Contact getContact() { return contact; }
    public final String getPhoneNumber() { return contact.getPhoneNumber(); }
    public final String getEmail() { return contact.getEmail(); }

    public final void setContact(Contact contact) {
        this.contact = Validator.required(contact, "Contact");
    }

    @Override
    public String describe() {
        return name + " (age " + age + ") | " + contact;
    }
}
