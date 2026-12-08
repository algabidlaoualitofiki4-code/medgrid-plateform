import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useSelectedUnit } from '../../../shared/config/unitScope';
import {
  getBedSummary,
  getBeds,
  getVitalHistory,
  updateBedStatus,
} from './telemetryController';

const REFRESH_INTERVAL_MS = 4_000;

export function useTelemetryDashboard() {
  const [selectedUnit] = useSelectedUnit();
  const [beds, setBeds] = useState([]);
  const [summary, setSummary] = useState(null);
  const [measurements, setMeasurements] = useState([]);
  const [selectedBedId, setSelectedBedId] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('TOUS');
  const [severityFilter, setSeverityFilter] = useState('TOUS');
  const [unitFilter, setUnitFilter] = useState(selectedUnit || 'TOUTES');
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const [actionPending, setActionPending] = useState(false);
  const [lastUpdatedAt, setLastUpdatedAt] = useState(null);
  const refreshInFlight = useRef(false);

  useEffect(() => {
    setUnitFilter(selectedUnit || 'TOUTES');
  }, [selectedUnit]);

  const selectedBed = beds.find((bed) => bed.bedId === selectedBedId) || null;

  const refresh = useCallback(async () => {
    if (refreshInFlight.current) return;
    refreshInFlight.current = true;
    setLoading((current) => current && beds.length === 0);
    try {
      const [nextBeds, nextSummary] = await Promise.all([getBeds(), getBedSummary()]);
      setBeds(nextBeds);
      setSummary(nextSummary);
      setSelectedBedId((current) =>
        nextBeds.some((bed) => bed.bedId === current) ? current : nextBeds[0]?.bedId || '',
      );
      if (selectedBedId) {
        const history = await getVitalHistory(selectedBedId);
        setMeasurements(Array.isArray(history?.measurements) ? history.measurements : []);
      } else {
        setMeasurements([]);
      }
      setError(null);
      setLastUpdatedAt(new Date());
    } catch (requestError) {
      setError(requestError);
    } finally {
      setLoading(false);
      refreshInFlight.current = false;
    }
  }, [beds.length, selectedBedId]);

  useEffect(() => {
    void refresh();
    const timer = window.setInterval(() => void refresh(), REFRESH_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [refresh]);

  const visibleBeds = useMemo(() => {
    const term = search.trim().toLocaleLowerCase();
    return beds.filter((bed) => {
      const matchesSearch =
        !term ||
        bed.bedId.toLocaleLowerCase().includes(term) ||
        bed.unitId.toLocaleLowerCase().includes(term) ||
        bed.patientId.toLocaleLowerCase().includes(term);
      return (
        matchesSearch &&
        (statusFilter === 'TOUS' || bed.status === statusFilter) &&
        (severityFilter === 'TOUS' || bed.severity === severityFilter) &&
        (unitFilter === 'TOUTES' || bed.unitId === unitFilter)
      );
    });
  }, [beds, search, severityFilter, statusFilter, unitFilter]);

  const selectBed = useCallback((bedId) => {
    setSelectedBedId(bedId);
  }, []);

  const applyStatus = useCallback(
    async (status, context) => {
      if (!selectedBed) return;
      setActionPending(true);
      setError(null);
      try {
        const updatedBed = await updateBedStatus(selectedBed, status, context);
        setBeds((current) =>
          current.map((bed) =>
            bed.bedId === updatedBed.bedId ? { ...bed, ...updatedBed } : bed,
          ),
        );
        await refresh();
        return true;
      } catch (requestError) {
        setError(requestError);
        return false;
      } finally {
        setActionPending(false);
      }
    },
    [refresh, selectedBed],
  );

  return {
    beds,
    visibleBeds,
    summary,
    measurements,
    selectedBed,
    selectedBedId,
    selectBed,
    search,
    setSearch,
    statusFilter,
    setStatusFilter,
    severityFilter,
    setSeverityFilter,
    unitFilter,
    setUnitFilter,
    units: [...new Set(beds.map((bed) => bed.unitId).filter(Boolean))].sort(),
    error,
    loading,
    actionPending,
    lastUpdatedAt,
    refresh,
    applyStatus,
  };
}
