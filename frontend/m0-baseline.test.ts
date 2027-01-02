import { existsSync, readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import { describe, expect, it } from 'vitest';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');

describe('m0 baseline documents', () => {
  it('frozen matrix exists and is version 1.1.0', () => {
    const p = resolve(root, 'docs/03-quality/MATRIX.csv');
    expect(existsSync(p)).toBe(true);
    expect(readFileSync(p, 'utf8')).toContain('1.1.0');
  });
});
