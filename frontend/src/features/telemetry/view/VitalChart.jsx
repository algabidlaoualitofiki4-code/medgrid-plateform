import { useMemo } from 'react';

const CHART_WIDTH = 360;
const CHART_HEIGHT = 124;
const PADDING = { top: 12, right: 10, bottom: 20, left: 10 };

function formatValue(value, unit) {
  const digits = unit === '°C' ? 1 : 0;
  return `${Number(value).toFixed(digits)} ${unit}`;
}

export function VitalChart({ definition, measurements }) {
  const points = useMemo(
    () =>
      measurements
        .filter(
          (measurement) =>
            measurement.type === definition.type && Number.isFinite(Number(measurement.value)),
        )
        .slice(-48),
    [definition.type, measurements],
  );

  const path = useMemo(() => {
    if (points.length < 2) return '';
    const values = points.map((point) => Number(point.value));
    const min = Math.min(...values);
    const max = Math.max(...values);
    const span = max - min || Math.max(Math.abs(max) * 0.08, 1);
    const chartWidth = CHART_WIDTH - PADDING.left - PADDING.right;
    const chartHeight = CHART_HEIGHT - PADDING.top - PADDING.bottom;
    return values
      .map((value, index) => {
        const x = PADDING.left + (index / (values.length - 1)) * chartWidth;
        const y = PADDING.top + ((max + span * 0.08 - value) / (span * 1.16)) * chartHeight;
        return `${index === 0 ? 'M' : 'L'} ${x.toFixed(1)} ${y.toFixed(1)}`;
      })
      .join(' ');
  }, [points]);

  const latest = points.at(-1);
  const first = points[0];
  const latestAt = latest ? new Date(latest.measuredAt) : null;

  return (
    <article className="telemetry-chart-card">
      <header className="telemetry-chart-header">
        <div>
          <span className="telemetry-chart-label">{definition.label}</span>
          <strong className="telemetry-chart-value">
            {latest ? formatValue(latest.value, latest.unit || definition.unit) : '—'}
          </strong>
        </div>
        <span className="telemetry-chart-tag">{definition.shortLabel}</span>
      </header>
      {points.length < 2 ? (
        <div className="telemetry-chart-empty">En attente de mesures</div>
      ) : (
        <svg
          className="telemetry-chart"
          viewBox={`0 0 ${CHART_WIDTH} ${CHART_HEIGHT}`}
          role="img"
          aria-label={`Courbe ${definition.label}`}
        >
          {[0, 1, 2, 3].map((line) => {
            const y =
              PADDING.top +
              (line / 3) * (CHART_HEIGHT - PADDING.top - PADDING.bottom);
            return (
              <line
                key={line}
                x1={PADDING.left}
                x2={CHART_WIDTH - PADDING.right}
                y1={y}
                y2={y}
                className="telemetry-chart-gridline"
              />
            );
          })}
          <path d={path} fill="none" stroke={definition.color} strokeWidth="2.5" />
          <circle
            cx={CHART_WIDTH - PADDING.right}
            cy={Number(path.match(/L [\d.]+ ([\d.]+)$/)?.[1] || 0)}
            r="3.5"
            fill={definition.color}
          />
        </svg>
      )}
      <footer className="telemetry-chart-footer">
        <span>{first ? new Date(first.measuredAt).toLocaleTimeString() : '—'}</span>
        <span>{points.length} mesures</span>
        <span>{latestAt ? latestAt.toLocaleTimeString() : '—'}</span>
      </footer>
    </article>
  );
}
