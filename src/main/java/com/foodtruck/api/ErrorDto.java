package com.foodtruck.api;

/** JSON body for every API error: {@code {"error":"message"}}. */
public class ErrorDto {

    private String error;

    public ErrorDto() {
    }

    public ErrorDto(String error) {
        this.error = error;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
