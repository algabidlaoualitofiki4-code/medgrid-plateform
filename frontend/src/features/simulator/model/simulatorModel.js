export const SIMULATOR_PROFILES = Object.freeze(['NORMAL', 'SURVEILLANCE', 'CRITIQUE']);
export const SIMULATOR_UNITS = Object.freeze(['USI-A', 'USI-B', 'URG-1', 'MED-1']);
export const MAX_MEASUREMENTS_PER_SECOND = 200;

export function simulatorIsRunning(status) {
  return status?.state === 'RUNNING';
}

export function simulatorMetrics(status = {}) {
  return [
    ['Mesures générées', status.generatedCount],
    ['Mesures envoyées', status.sentCount],
    ['Mesures persistées', status.persistedCount],
    ['Mesures rejetées', status.rejectedCount],
  ];
}
