package com.rentnest.rentnest.dto.property;

import java.util.List;

/** The people who can be chosen for a property. */
public record PropertyPeopleResponse(List<PersonResponse> landlords, List<PersonResponse> managers) {
}
