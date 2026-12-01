import { useEffect, useRef } from "react";

type Point = readonly [x: number, y: number];
type Curve = readonly [
  start: Point,
  control1: Point,
  control2: Point,
  end: Point,
];

type AuroraLayer = {
  top: Curve;
  bottom: Curve;
  stops: readonly (readonly [position: number, color: string])[];
  blur: number;
};

// Control points are fractions of the canvas so the same curves scale with the page.
const layers: readonly AuroraLayer[] = [
  {
    top: [
      [-0.14, 0.66],
      [0.16, 0.84],
      [0.36, 0.38],
      [1.14, 0.42],
    ],
    bottom: [
      [-0.14, 1.16],
      [0.24, 1.12],
      [0.68, 1.16],
      [1.14, 1.12],
    ],
    stops: [
      [0, "#21b5c34d"],
      [0.35, "#4fb9bb80"],
      [0.7, "#117b8373"],
      [1, "#d7f1ee4d"],
    ],
    blur: 48,
  },
  {
    top: [
      [-0.1, 0.71],
      [0.19, 0.81],
      [0.36, 0.43],
      [1.1, 0.46],
    ],
    bottom: [
      [-0.1, 0.96],
      [0.26, 0.95],
      [0.56, 0.79],
      [1.1, 0.85],
    ],
    stops: [
      [0, "#21b5c340"],
      [0.28, "#21b5c3ad"],
      [0.54, "#117b83a8"],
      [0.78, "#105e648f"],
      [1, "#a9e2db38"],
    ],
    blur: 18,
  },
  {
    top: [
      [-0.06, 0.708],
      [0.19, 0.804],
      [0.36, 0.424],
      [1.06, 0.454],
    ],
    bottom: [
      [-0.06, 0.722],
      [0.19, 0.826],
      [0.37, 0.454],
      [1.06, 0.474],
    ],
    stops: [
      [0, "#ffffff00"],
      [0.24, "#fffffff2"],
      [0.52, "#eef9f8eb"],
      [0.82, "#d7f1ee7a"],
      [1, "#ffffff00"],
    ],
    blur: 7,
  },
  {
    top: [
      [0.04, 0.768],
      [0.27, 0.838],
      [0.48, 0.522],
      [1.08, 0.545],
    ],
    bottom: [
      [0.04, 0.78],
      [0.27, 0.854],
      [0.49, 0.542],
      [1.08, 0.559],
    ],
    stops: [
      [0, "#ffffff00"],
      [0.36, "#ffffffad"],
      [0.68, "#d7f1ee8a"],
      [1, "#ffffff00"],
    ],
    blur: 12,
  },
];

export function AuroraBackground() {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const context = canvas?.getContext("2d");
    if (!canvas || !context) return;

    const draw = () => {
      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      if (!width || !height) return;

      const scale = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(width * scale);
      canvas.height = Math.round(height * scale);
      context.setTransform(scale, 0, 0, scale, 0, 0);

      for (const { top, bottom, stops, blur } of layers) {
        const [t0, t1, t2, t3] = top;
        const [b0, b1, b2, b3] = bottom;
        const gradient = context.createLinearGradient(
          0,
          height * 0.85,
          width,
          height * 0.25,
        );
        for (const [position, color] of stops) {
          gradient.addColorStop(position, color);
        }

        context.beginPath();
        context.moveTo(t0[0] * width, t0[1] * height);
        context.bezierCurveTo(
          t1[0] * width,
          t1[1] * height,
          t2[0] * width,
          t2[1] * height,
          t3[0] * width,
          t3[1] * height,
        );
        context.lineTo(b3[0] * width, b3[1] * height);
        context.bezierCurveTo(
          b2[0] * width,
          b2[1] * height,
          b1[0] * width,
          b1[1] * height,
          b0[0] * width,
          b0[1] * height,
        );
        context.closePath();
        context.filter = `blur(${blur * scale}px)`;
        context.fillStyle = gradient;
        context.fill();
      }

      canvas.dataset.drawn = "true";
    };

    let frame = 0;
    function queueDraw() {
      window.cancelAnimationFrame(frame);
      frame = window.requestAnimationFrame(draw);
    }

    const observer = new ResizeObserver(queueDraw);
    observer.observe(canvas);
    window.addEventListener("resize", queueDraw);

    return () => {
      observer.disconnect();
      window.removeEventListener("resize", queueDraw);
      window.cancelAnimationFrame(frame);
    };
  }, []);

  return <canvas ref={canvasRef} className="login-aurora" aria-hidden="true" />;
}
