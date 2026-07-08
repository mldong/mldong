package com.mldong.validation;

import jakarta.validation.groups.Default;

public class Groups {
    public interface Save extends Default {}
    public interface Update extends Default {}
}
