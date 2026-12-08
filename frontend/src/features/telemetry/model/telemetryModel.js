export const BED_STATUSES = Object.freeze({
  LIBRE: 'LIBRE',
  OCCUPE: 'OCCUPE',
  NETTOYAGE: 'NETTOYAGE',
  HORS_SERVICE: 'HORS_SERVICE',
});

export const CLINICAL_SEVERITIES = Object.freeze({
  NORMAL: 'NORMAL',
  SURVEILLANCE: 'SURVEILLANCE',
  CRITIQUE: 'CRITIQUE',
  INDETERMINE: 'INDETERMINE',
});

export const VITAL_TYPES = Object.freeze({
  HEART_RATE: 'HEART_RATE',
  SPO2: 'SPO2',
  BLOOD_PRESSURE_SYS: 'BLOOD_PRESSURE_SYS',
  BLOOD_PRESSURE_DIA: 'BLOOD_PRESSURE_DIA',
  TEMPERATURE: 'TEMPERATURE',
});

export const BED_STATUS_LABELS = Object.freeze({
  [BED_STATUSES.LIBRE]: 'Libre',
  [BED_STATUSES.OCCUPE]: 'Occupé',
  [BED_STATUSES.NETTOYAGE]: 'Nettoyage',
  [BED_STATUSES.HORS_SERVICE]: 'Hors service',
});

export const SEVERITY_LABELS = Object.freeze({
  [CLINICAL_SEVERITIES.NORMAL]: 'Stable',
  [CLINICAL_SEVERITIES.SURVEILLANCE]: 'Surveillance',
  [CLINICAL_SEVERITIES.CRITIQUE]: 'Critique',
  [CLINICAL_SEVERITIES.INDETERMINE]: 'Non classée',
});

export const VITAL_DEFINITIONS = Object.freeze([
  {
    type: VITAL_TYPES.HEART_RATE,
    label: 'Fréquence cardiaque',
    shortLabel: 'FC',
    unit: 'bpm',
    color: 'var(--color-vital-heart-rate)',
  },
  {
    type: VITAL_TYPES.SPO2,
    label: 'Saturation SpO₂',
    shortLabel: 'SpO₂',
    unit: '%',
    color: 'var(--color-vital-spo2)',
  },
  {
    type: VITAL_TYPES.BLOOD_PRESSURE_SYS,
    label: 'Pression systolique',
    shortLabel: 'TA syst.',
    unit: 'mmHg',
    color: 'var(--color-vital-bp-systolic)',
  },
  {
    type: VITAL_TYPES.BLOOD_PRESSURE_DIA,
    label: 'Pression diastolique',
    shortLabel: 'TA diast.',
    unit: 'mmHg',
    color: 'var(--color-vital-bp-diastolic)',
  },
  {
    type: VITAL_TYPES.TEMPERATURE,
    label: 'Température',
    shortLabel: 'Temp.',
    unit: '°C',
    color: 'var(--color-vital-temperature)',
  },
]);

export function normalizeBed(bed) {
  return {
    ...bed,
    bedId: String(bed?.bedId || ''),
    unitId: String(bed?.unitId || ''),
    status: Object.values(BED_STATUSES).includes(bed?.status)
      ? bed.status
      : BED_STATUSES.HORS_SERVICE,
    severity: Object.values(CLINICAL_SEVERITIES).includes(bed?.severity)
      ? bed.severity
      : CLINICAL_SEVERITIES.INDETERMINE,
    patientId: bed?.patientId || '',
    admissionId: bed?.admissionId || '',
  };
}

export function getVitalDefinition(type) {
  return VITAL_DEFINITIONS.find((definition) => definition.type === type);
}
