package com.recrutement.entity;

public enum ApplicationStatus {
    PENDING("En attente"),
    IN_ANALYSIS("En cours d'analyse"),
    SHORTLISTED("Présélectionné"),
    HR_INTERVIEW("Entretien RH"),
    TECH_INTERVIEW("Entretien technique"),
    ACCEPTED("Accepté"),
    REJECTED("Refusé");

    private final String label;

    ApplicationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
