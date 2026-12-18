export const CAPSULE_GAP = 8;
export function computeChrome(windowWidth, menuButton, safeBottom = 0) {
  const right = menuButton.left - CAPSULE_GAP;
  return {
    navBar: { paddingTop: menuButton.top, paddingRight: windowWidth - menuButton.left + CAPSULE_GAP, minHeight: menuButton.height + menuButton.top * 2 },
    brandBar: { top: menuButton.top, height: menuButton.height, right },
    backButton: { top: menuButton.top, height: menuButton.height, left: 16, right: 16 + menuButton.height },
    bottomBar: { paddingBottom: safeBottom },
  };
}
