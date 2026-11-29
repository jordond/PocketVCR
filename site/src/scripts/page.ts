// The page's one script, which Astro bundles: it starts the hero's deck and the three intro
// stages. Without it, each shows its rest frame. With reduced motion the deck's keys still work
// and the stages stay at rest.

import { startDeck } from './deck'
import { reducedMotion } from './motion'
import { startStage } from './stages'

for (const hero of document.querySelectorAll<HTMLElement>('[data-hero]')) startDeck(hero)
if (!reducedMotion()) for (const stage of document.querySelectorAll<HTMLElement>('[data-stage]')) startStage(stage)
