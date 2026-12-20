package com.foodtruck.api;

/** JSON body for PATCH /api/orders/{id}/status. */
public class StatusUpdateRequest {

    private String status;
    private Long version;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
