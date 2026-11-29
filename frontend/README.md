# MedGrid Frontend (React + TypeScript + Nginx)

## Structure des modules par responsable
- `src/api/` & `src/auth/` & `src/App.tsx` : Coque applicative, client HTTP (JWT, X-Correlation-Id, RFC 7807)
- `src/features/admissions/` : Patients, assistant d'admission 3 étapes, mode dégradé
- `src/features/telemetry/` : Grille des lits en direct et courbes constantes
- `src/features/billing/` : Vérification droits mutuelle, factures, PDF, paiements
- `src/features/planning/` & `src/features/system/` : Calendrier RDV, bandeau alertes SSE, audit & santé système
