package com.boreymongkul.checkin;

import org.springframework.http.HttpStatus;

/** A rule said no. The message is the Khmer text people already know from the old app. */
class RuleException extends RuntimeException {
  final HttpStatus status;

  RuleException(String message) {
    this(HttpStatus.BAD_REQUEST, message);
  }

  RuleException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }
}
