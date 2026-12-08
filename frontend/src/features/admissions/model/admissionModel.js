export const ADMISSION_STATUSES = Object.freeze([
  'EN_ATTENTE',
  'EN_COURS',
  'LIT_RESERVE',
  'EN_ATTENTE_LIT',
  'EN_ATTENTE_MUTUELLE',
  'ADMIS',
  'REJETE',
  'ANNULE',
]);

export function admissionPatientName(admission) {
  return [admission?.patientFirstName, admission?.patientLastName].filter(Boolean).join(' ') || 'Patient';
}

export function isAdmissionPending(admission) {
  return ['EN_ATTENTE', 'EN_COURS', 'LIT_RESERVE', 'EN_ATTENTE_LIT', 'EN_ATTENTE_MUTUELLE']
    .includes(admission?.status);
}
