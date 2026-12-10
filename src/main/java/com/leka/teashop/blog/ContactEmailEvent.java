package com.leka.teashop.blog;

import lombok.Getter;
import lombok.Setter;
import org.springframework.context.ApplicationEvent;

@Setter
@Getter
public class ContactEmailEvent extends ApplicationEvent {

    private final ContactDto contact;

    public ContactEmailEvent(ContactDto contact) {
        super(contact);
        this.contact = contact;
    }
}
