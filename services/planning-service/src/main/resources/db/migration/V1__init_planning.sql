CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE medecin (
                         id          UUID PRIMARY KEY,
                         nom         VARCHAR(100) NOT NULL,
                         prenom      VARCHAR(100) NOT NULL,
                         specialite  VARCHAR(100) NOT NULL,
                         actif       BOOLEAN      NOT NULL DEFAULT TRUE,
                         version     BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE creneau (
                         id          UUID PRIMARY KEY,
                         medecin_id  UUID        NOT NULL REFERENCES medecin(id),
                         debut       TIMESTAMPTZ NOT NULL,
                         fin         TIMESTAMPTZ NOT NULL,
                         version     BIGINT      NOT NULL DEFAULT 0,
                         CONSTRAINT ck_creneau_duree CHECK (fin > debut),
                         CONSTRAINT ex_creneau_chevauchement
                             EXCLUDE USING gist (medecin_id WITH =, tstzrange(debut, fin) WITH &&)
);

CREATE TABLE rendez_vous (
                             id             UUID PRIMARY KEY,
                             creneau_id     UUID         NOT NULL REFERENCES creneau(id),
                             medecin_id     UUID         NOT NULL REFERENCES medecin(id),
                             patient_id     UUID         NOT NULL,
                             statut         VARCHAR(20)  NOT NULL DEFAULT 'PLANIFIE',
                             motif          VARCHAR(255),
                             rappel_envoye  BOOLEAN      NOT NULL DEFAULT FALSE,
                             created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
                             version        BIGINT       NOT NULL DEFAULT 0,
                             CONSTRAINT ck_rdv_statut CHECK (statut IN ('PLANIFIE','HONORE','ANNULE'))
);

-- Un créneau ne peut avoir qu'un seul rendez-vous actif
CREATE UNIQUE INDEX ux_rdv_creneau_actif
    ON rendez_vous (creneau_id) WHERE statut <> 'ANNULE';

CREATE INDEX ix_rdv_patient ON rendez_vous (patient_id);
CREATE INDEX ix_creneau_medecin_debut ON creneau (medecin_id, debut);