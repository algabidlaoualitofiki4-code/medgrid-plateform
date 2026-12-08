import { useCallback, useEffect, useState } from 'react';
import {
  cancelAppointment,
  createAppointment,
  createDoctor,
  createSlot,
  deleteSlot,
  getAppointment,
  getAvailableSlots,
  getDoctors,
  moveAppointment,
} from '../controller/planningController';
import { searchPatients } from '../../admissions/controller/admissionController';
import { formatDateTime } from '../model/planningModel';
import { pagedContent } from '../../../shared/api/query';
import { ConfirmAction } from '../../../shared/ui/ConfirmAction';
import { EmptyState, LoadingState, SuccessMessage } from '../../../shared/ui/AsyncState';
import { ProblemAlert } from '../../../views/ProblemAlert';

const today = () => new Date().toISOString().slice(0, 10);
const offsetDateTime = (value) => value ? new Date(value).toISOString() : '';

export function PlanningPage() {
  const [doctors, setDoctors] = useState([]);
  const [selectedDoctor, setSelectedDoctor] = useState('');
  const [slots, setSlots] = useState([]);
  const [date, setDate] = useState(today());
  const [recentAppointments, setRecentAppointments] = useState([]);
  const [lookupId, setLookupId] = useState('');
  const [appointmentResult, setAppointmentResult] = useState(null);
  const [patientSearch, setPatientSearch] = useState({ lastName: '', dateOfBirth: '' });
  const [patients, setPatients] = useState([]);
  const [doctorForm, setDoctorForm] = useState({ nom: '', prenom: '', specialite: '' });
  const [slotForm, setSlotForm] = useState({ debut: '', fin: '' });
  const [appointmentForm, setAppointmentForm] = useState({ patientId: '', creneauId: '', motif: '' });
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState('');

  const refreshDoctors = useCallback(async (signal) => {
    try {
      const result = await getDoctors({}, { signal });
      const items = pagedContent(result);
      setDoctors(items);
      setSelectedDoctor((current) => items.some((doctor) => doctor.id === current) ? current : items[0]?.id || '');
      setError(null);
    } catch (requestError) {
      if (requestError?.name !== 'AbortError') setError(requestError);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void refreshDoctors(controller.signal);
    return () => controller.abort();
  }, [refreshDoctors]);

  const refreshSlots = useCallback(async () => {
    if (!selectedDoctor || !date) {
      setSlots([]);
      return;
    }
    try {
      const available = await getAvailableSlots(selectedDoctor, date);
      setSlots(Array.isArray(available) ? available : []);
    } catch (requestError) {
      setError(requestError);
    }
  }, [date, selectedDoctor]);

  useEffect(() => {
    void refreshSlots();
  }, [refreshSlots]);

  const run = async (action, message) => {
    setBusy(true);
    setError(null);
    setSuccess('');
    try {
      const result = await action();
      setSuccess(message);
      return result;
    } catch (requestError) {
      setError(requestError);
      return null;
    } finally {
      setBusy(false);
    }
  };

  const saveDoctor = async (event) => {
    event.preventDefault();
    await run(async () => {
      await createDoctor(doctorForm);
      await refreshDoctors();
      setDoctorForm({ nom: '', prenom: '', specialite: '' });
    }, 'Médecin ajouté au planning.');
  };

  const saveSlot = async (event) => {
    event.preventDefault();
    if (!selectedDoctor) return;
    await run(async () => {
      await createSlot(selectedDoctor, {
        debut: offsetDateTime(slotForm.debut),
        fin: offsetDateTime(slotForm.fin),
      });
      await refreshSlots();
      setSlotForm({ debut: '', fin: '' });
    }, 'Créneau ajouté.');
  };

  const bookAppointment = async (event) => {
    event.preventDefault();
    const appointment = await run(
      () => createAppointment(appointmentForm),
      'Rendez-vous créé.',
    );
    if (appointment) {
      setRecentAppointments((items) => [appointment, ...items].slice(0, 8));
      setAppointmentForm((current) => ({ ...current, creneauId: '', motif: '' }));
    }
  };

  const findPatients = async (event) => {
    event.preventDefault();
    setError(null);
    try {
      const results = await searchPatients(patientSearch);
      setPatients(Array.isArray(results) ? results : []);
    } catch (requestError) {
      setError(requestError);
    }
  };

  const lookupAppointment = async (event) => {
    event.preventDefault();
    await run(async () => setAppointmentResult(await getAppointment(lookupId)), 'Rendez-vous chargé.');
  };

  const removeSlot = async (slotId) => {
    await run(async () => {
      await deleteSlot(slotId);
      await refreshSlots();
    }, 'Créneau supprimé.');
  };

  const markCancelled = async (appointment) => {
    const updated = await run(() => cancelAppointment(appointment.id), 'Rendez-vous annulé.');
    if (updated) {
      setAppointmentResult(updated);
      setRecentAppointments((items) => items.map((item) => item.id === updated.id ? updated : item));
    }
  };

  const [moveSlotId, setMoveSlotId] = useState('');
  const move = async (appointment) => {
    const updated = await run(
      () => moveAppointment(appointment.id, moveSlotId),
      'Rendez-vous déplacé.',
    );
    if (updated) {
      setAppointmentResult(updated);
      setRecentAppointments((items) => items.map((item) => item.id === updated.id ? updated : item));
    }
  };

  if (loading) return <LoadingState label="Chargement du planning" />;

  return (
    <section className="clinical-page" aria-labelledby="planning-title">
      <header className="clinical-heading">
        <div>
          <p className="clinical-eyebrow">Organisation des soins</p>
          <h1 id="planning-title">Planning médical</h1>
          <p>Gestion des médecins et créneaux, prise de rendez-vous et actions de déplacement ou d’annulation.</p>
        </div>
        <span className="ui-badge ui-badge-info">Fuseau du service : Africa/Tunis</span>
      </header>
      <ProblemAlert error={error} />
      <SuccessMessage onDismiss={() => setSuccess('')}>{success}</SuccessMessage>

      <div className="clinical-grid">
        <section className="clinical-card grid-span-5">
          <div className="clinical-card-heading"><div><h2>Référentiel médecin</h2><p>{doctors.length} médecin(s) chargé(s).</p></div></div>
          <div className="clinical-field">
            <label htmlFor="doctor-select">Médecin actif</label>
            <select id="doctor-select" value={selectedDoctor} onChange={(event) => setSelectedDoctor(event.target.value)}>
              {doctors.map((doctor) => <option key={doctor.id} value={doctor.id}>{doctor.prenom} {doctor.nom} · {doctor.specialite}</option>)}
            </select>
          </div>
          {!doctors.length && <EmptyState title="Aucun médecin" detail="Créez un médecin pour configurer ses créneaux." />}
          <form className="clinical-form doctor-form" onSubmit={(event) => void saveDoctor(event)}>
            <h3>Ajouter un médecin</h3>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="doctor-first">Prénom</label><input id="doctor-first" required value={doctorForm.prenom} onChange={(event) => setDoctorForm({ ...doctorForm, prenom: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="doctor-last">Nom</label><input id="doctor-last" required value={doctorForm.nom} onChange={(event) => setDoctorForm({ ...doctorForm, nom: event.target.value })} /></div>
            </div>
            <div className="clinical-field"><label htmlFor="doctor-speciality">Spécialité</label><input id="doctor-speciality" required value={doctorForm.specialite} onChange={(event) => setDoctorForm({ ...doctorForm, specialite: event.target.value })} /></div>
            <button className="ui-button ui-button-secondary" type="submit" disabled={busy}>Créer médecin</button>
          </form>
        </section>

        <section className="clinical-card grid-span-7">
          <div className="clinical-card-heading"><div><h2>Créneaux disponibles</h2><p>Le service exige une date au format ISO et retourne uniquement les créneaux libres.</p></div></div>
          <div className="clinical-form-row">
            <div className="clinical-field"><label htmlFor="planning-date">Date</label><input id="planning-date" type="date" value={date} onChange={(event) => setDate(event.target.value)} /></div>
            <button className="ui-button ui-button-secondary" type="button" onClick={() => void refreshSlots()}>Actualiser</button>
          </div>
          <form className="clinical-form slot-form" onSubmit={(event) => void saveSlot(event)}>
            <h3>Ajouter un créneau</h3>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="slot-start">Début</label><input id="slot-start" type="datetime-local" required value={slotForm.debut} onChange={(event) => setSlotForm({ ...slotForm, debut: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="slot-end">Fin</label><input id="slot-end" type="datetime-local" required value={slotForm.fin} onChange={(event) => setSlotForm({ ...slotForm, fin: event.target.value })} /></div>
            </div>
            <button className="ui-button ui-button-secondary" type="submit" disabled={busy || !selectedDoctor}>Ajouter un créneau</button>
          </form>
          {slots.length ? (
            <div className="ui-table-wrap">
              <table className="ui-table">
                <thead><tr><th>Début</th><th>Fin</th><th>Identifiant</th><th>Action</th></tr></thead>
                <tbody>{slots.map((slot) => (
                  <tr key={slot.id}>
                    <td>{formatDateTime(slot.debut)}</td><td>{formatDateTime(slot.fin)}</td>
                    <td><code className="ui-mono">{slot.id}</code></td>
                    <td><ConfirmAction
                      busy={busy}
                      title="Supprimer ce créneau ?"
                      detail="Cette action le retire des créneaux disponibles."
                      confirmLabel="Supprimer"
                      buttonClassName="ui-button ui-button-danger"
                      onConfirm={() => removeSlot(slot.id)}
                    >Supprimer</ConfirmAction></td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          ) : <EmptyState title="Aucun créneau disponible" detail="Choisissez un médecin et une date, ou ajoutez un créneau." />}
        </section>

        <section className="clinical-card grid-span-5">
          <div className="clinical-card-heading"><div><h2>Prendre un rendez-vous</h2><p>Les identifiants patient et créneau proviennent des services concernés.</p></div></div>
          <form className="clinical-form patient-lookup" onSubmit={(event) => void findPatients(event)}>
            <div className="clinical-form-row">
              <div className="clinical-field"><label htmlFor="planning-patient-last">Rechercher un patient</label><input id="planning-patient-last" placeholder="Nom" value={patientSearch.lastName} onChange={(event) => setPatientSearch({ ...patientSearch, lastName: event.target.value })} /></div>
              <div className="clinical-field"><label htmlFor="planning-patient-dob">Date de naissance</label><input id="planning-patient-dob" type="date" value={patientSearch.dateOfBirth} onChange={(event) => setPatientSearch({ ...patientSearch, dateOfBirth: event.target.value })} /></div>
              <button className="ui-button ui-button-secondary" type="submit">Rechercher</button>
            </div>
            {patients.length > 0 && (
              <div className="patient-results" aria-label="Patients trouvés">
                {patients.map((patient) => (
                  <button
                    className="patient-result"
                    type="button"
                    key={patient.id}
                    onClick={() => setAppointmentForm({ ...appointmentForm, patientId: patient.id })}
                  >
                    <span><strong>{patient.firstName} {patient.lastName}</strong><small>{patient.medicalRecordNumber || patient.id}</small></span>
                    <span className="ui-badge">{appointmentForm.patientId === patient.id ? 'Sélectionné' : 'Sélectionner'}</span>
                  </button>
                ))}
              </div>
            )}
          </form>
          <form className="clinical-form" onSubmit={(event) => void bookAppointment(event)}>
            <div className="clinical-field"><label htmlFor="appointment-patient">Identifiant patient</label><input id="appointment-patient" required value={appointmentForm.patientId} onChange={(event) => setAppointmentForm({ ...appointmentForm, patientId: event.target.value })} /></div>
            <div className="clinical-field"><label htmlFor="appointment-slot">Créneau</label>
              <select id="appointment-slot" required value={appointmentForm.creneauId} onChange={(event) => setAppointmentForm({ ...appointmentForm, creneauId: event.target.value })}>
                <option value="">Choisir un créneau</option>
                {slots.map((slot) => <option key={slot.id} value={slot.id}>{formatDateTime(slot.debut)}</option>)}
              </select>
            </div>
            <div className="clinical-field"><label htmlFor="appointment-reason">Motif (facultatif)</label><input id="appointment-reason" maxLength="255" value={appointmentForm.motif} onChange={(event) => setAppointmentForm({ ...appointmentForm, motif: event.target.value })} /></div>
            <button className="ui-button ui-button-primary" type="submit" disabled={busy || !slots.length}>Créer le rendez-vous</button>
          </form>
        </section>

        <section className="clinical-card grid-span-7">
          <div className="clinical-card-heading"><div><h2>Suivi des rendez-vous</h2><p>Le contrat REST ne fournit pas de liste globale ; les créations récentes restent visibles dans cette session.</p></div></div>
          <form className="clinical-form-row" onSubmit={(event) => void lookupAppointment(event)}>
            <div className="clinical-field"><label htmlFor="appointment-id">Identifiant de rendez-vous</label><input id="appointment-id" value={lookupId} onChange={(event) => setLookupId(event.target.value)} /></div>
            <button className="ui-button ui-button-secondary" type="submit" disabled={!lookupId}>Charger</button>
          </form>
          {appointmentResult && <AppointmentActions appointment={appointmentResult} slots={slots} busy={busy} moveSlotId={moveSlotId} setMoveSlotId={setMoveSlotId} onCancel={markCancelled} onMove={move} />}
          {recentAppointments.length > 0 && (
            <div className="ui-table-wrap">
              <table className="ui-table">
                <thead><tr><th>Créé</th><th>Statut</th><th>Identifiant</th><th>Action</th></tr></thead>
                <tbody>{recentAppointments.map((appointment) => (
                  <tr key={appointment.id}>
                    <td>{formatDateTime(appointment.createdAt)}</td><td>{appointment.statut}</td>
                    <td><code className="ui-mono">{appointment.id}</code></td>
                    <td><button className="ui-button ui-button-secondary" type="button" onClick={() => setAppointmentResult(appointment)}>Détails</button></td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
          {!appointmentResult && recentAppointments.length === 0 && <EmptyState title="Aucun rendez-vous récent" detail="Les rendez-vous créés dans cette session s’afficheront ici." />}
        </section>
      </div>
    </section>
  );
}

function AppointmentActions({ appointment, slots, busy, moveSlotId, setMoveSlotId, onCancel, onMove }) {
  return (
    <div className="appointment-detail">
      <div className="clinical-form-row">
        <span><small>Statut</small><strong>{appointment.statut}</strong></span>
        <span><small>Patient</small><strong className="ui-mono">{appointment.patientId}</strong></span>
        <span><small>Médecin</small><strong className="ui-mono">{appointment.medecinId}</strong></span>
      </div>
      {appointment.statut === 'PLANIFIE' && (
        <div className="clinical-actions">
          <ConfirmAction
            busy={busy}
            title="Annuler ce rendez-vous ?"
            detail="Le contrat autorise l’annulation des rendez-vous planifiés."
            confirmLabel="Annuler le rendez-vous"
            buttonClassName="ui-button ui-button-danger"
            onConfirm={() => onCancel(appointment)}
          >Annuler</ConfirmAction>
          <select aria-label="Nouveau créneau" value={moveSlotId} onChange={(event) => setMoveSlotId(event.target.value)}>
            <option value="">Nouveau créneau</option>
            {slots.map((slot) => <option key={slot.id} value={slot.id}>{formatDateTime(slot.debut)}</option>)}
          </select>
          <button className="ui-button ui-button-secondary" type="button" disabled={busy || !moveSlotId} onClick={() => void onMove(appointment)}>Déplacer</button>
        </div>
      )}
    </div>
  );
}
