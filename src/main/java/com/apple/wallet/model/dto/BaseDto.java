package com.apple.wallet.model.dto;

import java.io.Serializable;

/**
 * Base DTO class providing common response fields.
 */
public abstract class BaseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
