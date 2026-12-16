import '@testing-library/jest-dom/vitest';
import { configure } from '@testing-library/react';

// Prevent sporadic 1000ms waitFor timeouts under parallel jsdom test worker contention.
configure({ asyncUtilTimeout: 3000 });
