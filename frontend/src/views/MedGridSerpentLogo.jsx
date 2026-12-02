import React from "react";

export default function MedGridSerpentLogo({ size = 36, className = "" }) {
    return (
        <svg
            width={size}
            height={size}
            viewBox="0 0 40 40"
            fill="none"
            xmlns="http://www.w3.org/2000/svg"
            className={className}
            aria-hidden="true"
        >
            <rect
                x="2"
                y="2"
                width="36"
                height="36"
                rx="10"
                fill="currentColor"
                fillOpacity="0.12"
                stroke="currentColor"
                strokeWidth="1.5"
            />
            {/* Tige / axe vertical central */}
            <line
                x1="20"
                y1="8"
                x2="20"
                y2="32"
                stroke="currentColor"
                strokeWidth="2.2"
                strokeLinecap="round"
            />
            {/* Serpent enroulé autour de l'axe (esprit symbole santé / pharmacie) */}
            <path
                d="M14 28.5C14 25.5 26 25.5 26 22C26 18.5 14 18.5 14 15C14 12.5 20.5 11.5 25.5 11.5"
                stroke="currentColor"
                strokeWidth="2.3"
                strokeLinecap="round"
                strokeLinejoin="round"
            />
            {/* Tête de serpent orientée vers la droite */}
            <path
                d="M25.5 9.8L30.5 11.5L25.5 13.2Z"
                fill="currentColor"
            />
        </svg>
    );
}