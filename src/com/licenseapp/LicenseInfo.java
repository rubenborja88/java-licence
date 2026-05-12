package com.licenseapp;

import java.util.Date;

/**
 * Holds all decoded license fields.
 */
public class LicenseInfo {

    private String productCode;
    private int    licenseYear;
    private String deviceHash;
    private Date   validFrom;
    private Date   validTo;
    private byte[] signature;

    public LicenseInfo() {}

    public LicenseInfo(String productCode, int licenseYear, String deviceHash,
                       Date validFrom, Date validTo) {
        this.productCode = productCode;
        this.licenseYear = licenseYear;
        this.deviceHash  = deviceHash;
        this.validFrom   = validFrom;
        this.validTo     = validTo;
    }

    public String getProductCode()         { return productCode; }
    public void   setProductCode(String v) { this.productCode = v; }

    public int    getLicenseYear()         { return licenseYear; }
    public void   setLicenseYear(int v)    { this.licenseYear = v; }

    public String getDeviceHash()          { return deviceHash; }
    public void   setDeviceHash(String v)  { this.deviceHash = v; }

    public Date   getValidFrom()           { return validFrom; }
    public void   setValidFrom(Date v)     { this.validFrom = v; }

    public Date   getValidTo()             { return validTo; }
    public void   setValidTo(Date v)       { this.validTo = v; }

    public byte[] getSignature()           { return signature; }
    public void   setSignature(byte[] v)   { this.signature = v; }

    public String toString() {
        return "LicenseInfo{product=" + productCode +
               ", year=" + licenseYear +
               ", deviceHash=" + deviceHash +
               ", from=" + validFrom +
               ", to=" + validTo + "}";
    }
}
