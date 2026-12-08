import { useEffect, useState } from 'react';
import {
  confirmAdmission,
  createPatient,
  listAdmissions,
  reserveAdmissionBed,
  searchPatients,
  startAdmission,
} from '../controller/admissionController';
import { admissionPatientName } from '../model/admissionModel';
import { LoadingState, EmptyState, SuccessMessage } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';
import { ConfirmAction } from '../../../shared/ui/ConfirmAction';
import { useSelectedUnit } from '../../../shared/config/unitScope';

const WARDS = ['USI-A', 'USI-B', 'URG-1', 'MED-1'];

export function AdmissionsPage() {
  const [selectedUnit] = useSelectedUnit();
  const [patientSearch, setPatientSearch] = useState({ lastName: '', dateOfBirth: '' });
  const [patients, setPatients] = useState([]);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [ward, setWard] = useState(selectedUnit || WARDS[0]);
  const [patientForm, setPatientForm] = useState({
    firstName: '',
    lastName: '',
    dateOfBirth: '',
    medicalRecordNumber: '',
    gender: 'OTHER',
  });
  const [insuranceForm, setInsuranceForm] = useState({ mutualNumber: '', mutualCode: '' });
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState('');

  useEffect(() => {
    if (selectedUnit) setWard(selectedUnit);
  }, [selectedUnit]);

  useEffect(() => {
    if (!selectedPatient?.id) {
      setAdmissions([]);
      return undefined;
    }
    const controller = new AbortController();
    setLoading(true);
    listAdmissions(selectedPatient.id, { signal: controller.signal })
      .then((items) => setAdmissions(Array.isArray(items) ? items : []))
      .catch((requestError) => {
        if (requestError?.name !== 'AbortError') setError(requestError);
      })
      .finally(() => setLoading(false));
    return () => controller.abort();
  }, [selectedPatient?.id]);

  const run = async (action, message) => {
    setBusy(true);
    setError(null);
    setSuccess('');
    try {
      await action();
      setSuccess(message);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setBusy(false);
    }
  };

  const findPatients = async (event) => {
    event.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const results = await searchPatients(patientSearch);
      setPatients(Array.isArray(results) ? results : []);
      if (!results?.length) setSelectedPatient(null);
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
    }
  };

  const addPatient = async (event) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const created = await createPatient(patientForm);
      setPatients((items) => [created, ...items]);
      setSelectedPatient(created);
      setSuccess('Dossier patient créé.');
      setPatientForm({ firstName: '', lastName: '', dateOfBirth: '', medicalRecordNumber: '', gender: 'OTHER' });
    } catch (requestError) {
      setError(requestError);
    } finally {
      setBusy(false);
    }
  };

  const createAdmission = async (event) => {
    event.preventDefault();
    if (!selectedPatient) return;
    await run(async () => {
      const admission = await startAdmission({ patientId: selectedPatient.id, ward, notes: '' });
      setAdmissions((items) => [admission, ...items]);
    }, 'Admission ouverte.');
  };

  const reserve = async (admission) => {
    await run(async () => {
      const updated = await reserveAdmissionBed(admission.id, { ward: admission.ward || ward });
      setAdmissions((items) => items.map((item) => item.id === updated.id ? updated : item));
    }, 'Étape de réservation exécutée.');
  };

  const confirm = async (admission) => {
    await run(async () => {
      const updated = await confirmAdmission(
        admission.id,
        { ...insuranceForm, notes: admission.notes || '' },
        crypto.randomUUID(),
      );
      setAdmissions((items) => items.map((item) => item.id === updated.id ? updated : item));
    }, 'Vérification de la couverture terminée ou mise en attente.');
  };

  return (
    <section className="clinical-page" aria-labelledby="admissions-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Parcours patient</p>
          <h1 id="admissions-title">Admissions</h1>
          <p>Recherche du dossier, ouverture de séjour et suivi explicite des étapes de réservation et de couverture.</p>
        </div>
        <span className="ui-badge ui-badge-info">Saga avec état différé possible</span>
      </header>

      <ProblemAlert error={error} />
      <SuccessMessage onDismiss={() => setSuccess('')}>{success}</SuccessMessage>

      <div className="clinical-grid">
        <section className="clinical-card grid-span-6">
          <div className="clinical-card-heading">
            <div><h2>Rechercher un patient</h2><p>La recherche serveur accepte le nom et/ou la date de naissance.</p></div>
          </div>
          <form className="clinical-form" onSubmit={(event) => void findPatients(event)}>
            <div className="clinical-form-row">
              <div className="clinical-field">
                <label htmlFor="patient-last-name">Nom</label>
                <input id="patient-last-name" value={patientSearch.lastName} onChange={(event) => setPatientSearch({ ...patientSearch, lastName: event.target.value })} />
              </div>
              <div className="clinical-field">
                <label htmlFor="patient-dob">Date de naissance</label>
                <input id="patient-dob" type="date" value={patientSearch.dateOfBirth} onChange={(event) => setPatientSearch({ ...patientSearch, dateOfBirth: event.target.value })} />
              </div>
            </div>
            <button className="ui-button ui-button-primary" type="submit" disabled={loading}>Rechercher</button>
          </form>
          {loading && <LoadingState label="Recherche en cours" />}
          {patients.length > 0 && (
            <div className="patient-results" aria-label="Résultats de recherche">
              {patients.map((patient) => (
                <button
                  type="button"
                  className={selectedPatient?.id === patient.id ? 'patient-result is-selected' : 'patient-result'}
                  key={patient.id}
                  onClick={() => setSelectedPatient(patient)}
                >
                  <span><strong>{patient.firstName} {patient.lastName}</strong><small>{patient.medicalRecordNumber || patient.id}</small></span>
                  <span className="ui-badge">{patient.dateOfBirth || 'Date non renseignée'}</span>
                </button>
              ))}
            </div>
          )}
          {!loading && patients.length === 0 && (
            <EmptyState title="Aucun patient sélectionné" detail="Lancez une recherche, ou créez un dossier de démonstration dans le formulaire voisin." />
          )}
        </section>

        <section className="clinical-card grid-span-6">
          <div className="clinical-card-heading">
            <div><h2>Nouveau dossier patient</h2><p>Les champs suivent le DTO PatientDTO exposé par le service.</p></div>
          </div>
          <form className="clinical-form" onSubmit={(event) => void addPatient(event)}>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="new-first-name">Prénom</label><input id="new-first-name" required value={patientForm.firstName} onChange={(event) => setPatientForm({ ...patientForm, firstName: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="new-last-name">Nom</label><input id="new-last-name" required value={patientForm.lastName} onChange={(event) => setPatientForm({ ...patientForm, lastName: event.target.value })} /></div>
            </div>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="new-dob">Date de naissance</label><input id="new-dob" type="date" required value={patientForm.dateOfBirth} onChange={(event) => setPatientForm({ ...patientForm, dateOfBirth: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="new-mrn">Numéro de dossier</label><input id="new-mrn" required value={patientForm.medicalRecordNumber} onChange={(event) => setPatientForm({ ...patientForm, medicalRecordNumber: event.target.value })} /></div>
            </div>
            <div className="clinical-field">
              <label htmlFor="new-gender">Genre</label>
              <select id="new-gender" value={patientForm.gender} onChange={(event) => setPatientForm({ ...patientForm, gender: event.target.value })}>
                <option value="OTHER">Non précisé</option><option value="FEMALE">Femme</option><option value="MALE">Homme</option>
              </select>
            </div>
            <button className="ui-button ui-button-secondary" type="submit" disabled={busy}>Créer le dossier</button>
          </form>
        </section>

        <section className="clinical-card grid-span-full">
          <div className="clinical-card-heading">
            <div><h2>Séjour sélectionné</h2><p>{selectedPatient ? `${selectedPatient.firstName} ${selectedPatient.lastName}` : 'Sélectionnez un patient pour charger ou ouvrir un séjour.'}</p></div>
          </div>
          {selectedPatient && (
            <form className="clinical-toolbar" onSubmit={(event) => void createAdmission(event)}>
              <div className="clinical-field">
                <label htmlFor="admission-ward">Unité demandée</label>
                <select id="admission-ward" value={ward} onChange={(event) => setWard(event.target.value)}>{WARDS.map((unit) => <option key={unit}>{unit}</option>)}</select>
              </div>
              <button className="ui-button ui-button-primary" type="submit" disabled={busy}>Ouvrir une admission</button>
            </form>
          )}
          {loading ? <LoadingState label="Chargement des admissions" /> : admissions.length === 0 ? (
            <EmptyState title="Aucun séjour associé" detail="Les séjours s’affichent ici après la sélection du patient." />
          ) : (
            <div className="ui-table-wrap">
              <table className="ui-table">
                <thead><tr><th>Patient</th><th>Unité</th><th>Lit</th><th>État</th><th>Couverture</th><th>Actions</th></tr></thead>
                <tbody>
                  {admissions.map((admission) => {
                    const canReserve = ['EN_COURS', 'EN_ATTENTE_LIT'].includes(admission.status);
                    const canConfirm = ['LIT_RESERVE', 'EN_ATTENTE_MUTUELLE'].includes(admission.status);
                    return (
                      <tr key={admission.id}>
                        <td><strong>{admissionPatientName(admission)}</strong><small className="admission-id">{admission.id}</small></td>
                        <td>{admission.ward}</td>
                        <td>{admission.bedNumber || '—'}</td>
                        <td><span className={`ui-badge ${admission.status === 'ADMIS' ? 'ui-badge-success' : admission.status === 'REJETE' ? 'ui-badge-danger' : 'ui-badge-warning'}`}>{admission.status}</span></td>
                        <td>{admission.mutualStatus || 'Non vérifiée'}</td>
                        <td>
                          <div className="clinical-actions">
                            {canReserve && (
                              <ConfirmAction
                                busy={busy}
                                title="Réserver un lit ?"
                                detail={`Le service va demander une réservation dans ${admission.ward}.`}
                                confirmLabel="Réserver"
                                onConfirm={() => reserve(admission)}
                              >
                                Réserver
                              </ConfirmAction>
                            )}
                            {canConfirm && (
                              <ConfirmAction
                                busy={busy}
                                disabled={!insuranceForm.mutualNumber.trim()}
                                title="Vérifier la couverture ?"
                                detail="Le service peut retourner un résultat différé (HTTP 202) si l’assureur est indisponible."
                                confirmLabel="Vérifier"
                                onConfirm={() => confirm(admission)}
                              >
                                Vérifier couverture
                              </ConfirmAction>
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
          {admissions.some((admission) => ['LIT_RESERVE', 'EN_ATTENTE_MUTUELLE'].includes(admission.status)) && (
            <div className="clinical-form-row admission-insurance-form">
              <div className="clinical-field"><label htmlFor="mutual-number">Numéro d’assuré</label><input id="mutual-number" value={insuranceForm.mutualNumber} onChange={(event) => setInsuranceForm({ ...insuranceForm, mutualNumber: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="mutual-code">Code mutuelle</label><input id="mutual-code" value={insuranceForm.mutualCode} onChange={(event) => setInsuranceForm({ ...insuranceForm, mutualCode: event.target.value })} /></div>
            </div>
          )}
        </section>
      </div>
    </section>
  );
}
