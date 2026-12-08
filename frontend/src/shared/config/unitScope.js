import { useEffect, useState } from 'react';

const STORAGE_KEY = 'medgrid.selected-unit';
const UNIT_EVENT = 'medgrid:unit-changed';
export const HOSPITAL_UNITS = Object.freeze(['USI-A', 'USI-B', 'URG-1', 'MED-1']);

export function getSelectedUnit() {
  try {
    const value = window.localStorage.getItem(STORAGE_KEY) || '';
    return HOSPITAL_UNITS.includes(value) ? value : '';
  } catch {
    return '';
  }
}

export function updateSelectedUnit(value) {
  const unitId = HOSPITAL_UNITS.includes(value) ? value : '';
  try {
    if (unitId) window.localStorage.setItem(STORAGE_KEY, unitId);
    else window.localStorage.removeItem(STORAGE_KEY);
  } catch {
    // The in-memory update and event still allow the current page to work without storage.
  }
  window.dispatchEvent(new CustomEvent(UNIT_EVENT, { detail: unitId }));
}

export function useSelectedUnit() {
  const [unitId, setUnitId] = useState(getSelectedUnit);
  useEffect(() => {
    const update = (event) => {
      if (event instanceof CustomEvent) setUnitId(event.detail || '');
    };
    window.addEventListener(UNIT_EVENT, update);
    return () => window.removeEventListener(UNIT_EVENT, update);
  }, []);
  return [unitId, updateSelectedUnit];
}
