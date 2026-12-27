package com.rentnest.rentnest.service;

import com.rentnest.rentnest.dto.company.CompanySignUpRequest;
import com.rentnest.rentnest.security.CurrentUser;

public interface CompanyService {
    /** Creates the company and its first admin, and returns that admin. */
    CurrentUser signUp(CompanySignUpRequest request);
}
