import { useEffect, useRef } from 'react';

const GOLDEN_RATIO = (1 + Math.sqrt(5)) / 2;

function createMesh() {
  const count = 78;
  const points = [];
  for (let index = 0; index < count; index += 1) {
    const y = 1 - (index / (count - 1)) * 2;
    const radius = Math.sqrt(1 - y * y);
    const angle = (2 * Math.PI * index) / GOLDEN_RATIO;
    points.push({
      x: Math.cos(angle) * radius,
      y,
      z: Math.sin(angle) * radius,
    });
  }

  const edges = [];
  const adjacency = points.map(() => new Set());
  for (let first = 0; first < points.length; first += 1) {
    for (let second = first + 1; second < points.length; second += 1) {
      const a = points[first];
      const b = points[second];
      const distance = Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
      if (distance < 0.43) {
        edges.push([first, second]);
        adjacency[first].add(second);
        adjacency[second].add(first);
      }
    }
  }

  const faces = [];
  for (let first = 0; first < points.length; first += 1) {
    for (const second of adjacency[first]) {
      if (second <= first) continue;
      for (const third of adjacency[second]) {
        if (third > second && adjacency[first].has(third)) {
          faces.push([first, second, third]);
        }
      }
    }
  }
  return { points, edges, faces };
}

const mesh = createMesh();
const pulseEdges = mesh.edges.filter((_, index) => index % 18 === 0);

export function LoginGeometry() {
  const canvasRef = useRef(null);
  const stageRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const stage = stageRef.current;
    const context = canvas?.getContext('2d');
    if (!canvas || !stage || !context) {
      return undefined;
    }

    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    const pointer = { x: 0, y: 0, targetX: 0, targetY: 0 };
    const dimensions = { width: 0, height: 0, ratio: 1 };
    let frameId;
    let startTime = performance.now();

    const resize = () => {
      const bounds = stage.getBoundingClientRect();
      dimensions.width = bounds.width;
      dimensions.height = bounds.height;
      dimensions.ratio = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(bounds.width * dimensions.ratio);
      canvas.height = Math.round(bounds.height * dimensions.ratio);
      canvas.style.width = `${bounds.width}px`;
      canvas.style.height = `${bounds.height}px`;
      render(performance.now());
    };

    const drawLine = (first, second, alpha, width = 1) => {
      context.beginPath();
      context.moveTo(first.x, first.y);
      context.lineTo(second.x, second.y);
      context.strokeStyle = `rgba(147, 197, 253, ${alpha})`;
      context.lineWidth = width;
      context.stroke();
    };

    const render = (now) => {
      if (!dimensions.width || !dimensions.height) {
        return;
      }
      const { width, height, ratio } = dimensions;
      context.setTransform(ratio, 0, 0, ratio, 0, 0);
      context.clearRect(0, 0, width, height);

      const elapsed = reducedMotion.matches ? 0 : (now - startTime) / 1000;
      pointer.x += (pointer.targetX - pointer.x) * 0.035;
      pointer.y += (pointer.targetY - pointer.y) * 0.035;
      const compact = width < 960;
      const narrow = width < 480;
      const radius = compact
        ? Math.min(
            width * (narrow ? 0.28 : 0.24),
            height * (narrow ? 0.2 : 0.29),
            narrow ? 110 : 180,
          )
        : Math.min(width * 0.37, height * 0.58, 560, (width - 536) * 0.52);
      const centers = narrow
        ? [
            { x: width * 0.22, y: height * 0.08 },
            { x: width * 0.78, y: height * 0.92 },
          ]
        : compact
          ? [
              { x: width * 0.06, y: height * 0.5 },
              { x: width * 0.94, y: height * 0.5 },
            ]
        : [
              { x: width * 0.15, y: height * 0.5 },
              { x: width * 0.85, y: height * 0.5 },
            ];

      centers.forEach((center, sphereIndex) => {
        const direction = sphereIndex === 0 ? 1 : -1;
        const rotationY = direction * (elapsed * 0.12 + pointer.x * 0.1);
        const rotationX = elapsed * 0.065 - pointer.y * 0.075;
        const sinX = Math.sin(rotationX);
        const cosX = Math.cos(rotationX);
        const sinY = Math.sin(rotationY);
        const cosY = Math.cos(rotationY);
        const projected = mesh.points.map((point) => {
          const x = point.x * cosY - point.z * sinY;
          const z = point.x * sinY + point.z * cosY;
          const y = point.y * cosX - z * sinX;
          const depth = point.y * sinX + z * cosX;
          const perspective = 3.4 / (3.4 - depth * 0.72);
          return {
            x: center.x + x * radius * perspective,
            y: center.y + y * radius * perspective,
            depth,
          };
        });

        mesh.faces
          .map(([first, second, third]) => ({
            vertices: [projected[first], projected[second], projected[third]],
          }))
          .sort(
            (first, second) =>
              first.vertices.reduce((sum, point) => sum + point.depth, 0) -
              second.vertices.reduce((sum, point) => sum + point.depth, 0),
          )
          .forEach(({ vertices }) => {
            const depth = vertices.reduce((sum, point) => sum + point.depth, 0) / 3;
            const frontness = Math.max(0, (depth + 0.35) / 1.35);
            context.beginPath();
            context.moveTo(vertices[0].x, vertices[0].y);
            context.lineTo(vertices[1].x, vertices[1].y);
            context.lineTo(vertices[2].x, vertices[2].y);
            context.closePath();
            context.fillStyle = `rgba(96, 165, 250, ${0.018 + frontness * 0.026})`;
            context.fill();
          });

        mesh.edges.forEach(([first, second]) => {
          const a = projected[first];
          const b = projected[second];
          const depth = (a.depth + b.depth) / 2;
          const frontness = Math.max(0, (depth + 0.35) / 1.35);
          drawLine(a, b, 0.3 + frontness * 0.48, 0.7 + frontness * 0.6);
        });

        if (!reducedMotion.matches) {
          pulseEdges.forEach(([first, second], pulseIndex) => {
            const a = projected[first];
            const b = projected[second];
            const progress = (elapsed * 0.16 + pulseIndex / pulseEdges.length) % 1;
            const tail = Math.max(0, progress - 0.2);
            const trailStart = {
              x: a.x + (b.x - a.x) * tail,
              y: a.y + (b.y - a.y) * tail,
            };
            const head = {
              x: a.x + (b.x - a.x) * progress,
              y: a.y + (b.y - a.y) * progress,
            };
            drawLine(trailStart, head, 0.24, 3);
            drawLine(trailStart, head, 0.92, 1.2);
            context.beginPath();
            context.arc(head.x, head.y, 2.2, 0, Math.PI * 2);
            context.fillStyle = 'rgba(219, 234, 254, 0.98)';
            context.fill();
          });
        }

        projected
          .map((point, index) => ({ ...point, index }))
          .sort((a, b) => a.depth - b.depth)
          .forEach((point) => {
            const frontness = Math.max(0, (point.depth + 0.25) / 1.25);
            const size = 1.2 + frontness * 1.6;
            context.beginPath();
            context.arc(point.x, point.y, size, 0, Math.PI * 2);
            context.fillStyle = `rgba(191, 219, 254, ${0.28 + frontness * 0.62})`;
            context.fill();
            if (point.index % 9 === 0) {
              context.beginPath();
              context.arc(point.x, point.y, size + 4, 0, Math.PI * 2);
              context.strokeStyle = `rgba(96, 165, 250, ${0.22 + frontness * 0.28})`;
              context.lineWidth = 1;
              context.stroke();
            }
          });
      });
    };

    const animate = (now) => {
      render(now);
      if (!reducedMotion.matches) {
        frameId = window.requestAnimationFrame(animate);
      }
    };

    const handlePointerMove = (event) => {
      if (reducedMotion.matches) {
        return;
      }
      const bounds = stage.getBoundingClientRect();
      const pointerX = ((event.clientX - bounds.left) / bounds.width - 0.5) * 2;
      const pointerY = ((event.clientY - bounds.top) / bounds.height - 0.5) * 2;
      pointer.targetX = Math.max(-1, Math.min(1, pointerX));
      pointer.targetY = Math.max(-1, Math.min(1, pointerY));
    };

    const handlePointerLeave = () => {
      pointer.targetX = 0;
      pointer.targetY = 0;
    };

    const handleMotionChange = () => {
      if (frameId) {
        window.cancelAnimationFrame(frameId);
      }
      startTime = performance.now();
      if (reducedMotion.matches) {
        pointer.x = 0;
        pointer.y = 0;
        pointer.targetX = 0;
        pointer.targetY = 0;
        render(performance.now());
      } else {
        frameId = window.requestAnimationFrame(animate);
      }
    };

    const resizeObserver = new ResizeObserver(resize);
    resizeObserver.observe(stage);
    window.addEventListener('resize', resize);
    window.addEventListener('pointermove', handlePointerMove);
    window.addEventListener('pointerleave', handlePointerLeave);
    reducedMotion.addEventListener('change', handleMotionChange);
    resize();
    if (!reducedMotion.matches) {
      frameId = window.requestAnimationFrame(animate);
    }

    return () => {
      resizeObserver.disconnect();
      window.removeEventListener('resize', resize);
      window.removeEventListener('pointermove', handlePointerMove);
      window.removeEventListener('pointerleave', handlePointerLeave);
      reducedMotion.removeEventListener('change', handleMotionChange);
      if (frameId) {
        window.cancelAnimationFrame(frameId);
      }
    };
  }, []);

  return (
    <aside className="login-visual" ref={stageRef} aria-hidden="true">
      <canvas className="geometry-canvas" ref={canvasRef} />
    </aside>
  );
}
