import assert from 'node:assert/strict';
import fs from 'node:fs';

import { computeChrome } from '../../miniprogram/utils/safe-layout.mjs';
const menu = {
  top: 48,
  bottom: 80,
  left: 278,
  right: 365,
  width: 87,
  height: 32,
};
const c = computeChrome(375, menu, 34);
assert.ok(c.brandBar.right <= menu.left - 8, 'brand bar stays left of capsule');
assert.ok(
  c.backButton.right <= c.brandBar.right,
  'back button stays within safe area',
);
assert.equal(c.bottomBar.paddingBottom, 34, 'bottom safe-area inset applied');
assert.ok(
  fs
    .readFileSync(
      new URL('../../miniprogram/styles/safe-area.wxss', import.meta.url),
      'utf8',
    )
    .includes('env(safe-area-inset-bottom)'),
);
console.log(
  JSON.stringify({ tc: 'TC-085', result: 'pass', menu, computed: c }),
);
