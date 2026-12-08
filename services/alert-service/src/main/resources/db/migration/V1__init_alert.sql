CREATE TABLE alerte (
                        id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        bed_id        VARCHAR(64)      NOT NULL,
                        patient_id    VARCHAR(64),
                        type_mesure   VARCHAR(20)      NOT NULL,
                        valeur        DOUBLE PRECISION NOT NULL,
                        regle         VARCHAR(80)      NOT NULL,
                        gravite       VARCHAR(10)      NOT NULL,
                        statut        VARCHAR(12)      NOT NULL DEFAULT 'OUVERTE',
                        created_at    TIMESTAMPTZ      NOT NULL DEFAULT now(),
                        acquittee_at  TIMESTAMPTZ,
                        acquittee_par VARCHAR(100),
                        resolue_at    TIMESTAMPTZ,
                        CONSTRAINT ck_alerte_gravite CHECK (gravite IN ('INFO','ALERTE','CRITIQUE')),
                        CONSTRAINT ck_alerte_statut  CHECK (statut IN ('OUVERTE','ACQUITTEE','RESOLUE'))
);
CREATE UNIQUE INDEX ux_alerte_active ON alerte (bed_id, regle) WHERE statut <> 'RESOLUE';

CREATE TABLE seuil_patient (
                               id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                               patient_id  VARCHAR(64) NOT NULL,
                               type_mesure VARCHAR(20) NOT NULL,
                               min_valeur  DOUBLE PRECISION,
                               max_valeur  DOUBLE PRECISION,
                               CONSTRAINT uq_seuil UNIQUE (patient_id, type_mesure)
);

CREATE TABLE evenement_traite (
                                  event_id  VARCHAR(100) PRIMARY KEY,
                                  traite_at TIMESTAMPTZ NOT NULL DEFAULT now()
);