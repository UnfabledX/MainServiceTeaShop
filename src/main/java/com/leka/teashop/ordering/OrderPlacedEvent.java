package com.leka.teashop.ordering;

/**
 * Published after a user has checked out; emails are sent once the transaction commits.
 */
public record OrderPlacedEvent(Long orderId) {
}
