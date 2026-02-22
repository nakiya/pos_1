// @ts-check
const { test, expect } = require('@playwright/test');

// Tests run sequentially against an isolated E2E server
// (port 3001, pos1-e2e.db — separate from the dev server).
// The database is wiped automatically on each run.
//
// Run: npm run e2e
// Run headed: npm run e2e:headed

test.describe.configure({ mode: 'serial' });

/** Navigate to page, waiting for system to be ready first. */
async function gotoReady(page, navText) {
  await page.goto('/');
  await expect(page.locator('button.nav-btn:has-text("Accounts")'))
    .toBeVisible({ timeout: 10000 });
  if (navText) {
    await page.click(`button.nav-btn:has-text("${navText}")`);
  }
}

test.describe('POS1 E2E', () => {

  // --- Setup ---

  test('shows setup page on fresh database', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('h2')).toHaveText('System Setup');
    await expect(page.locator('button.nav-btn:has-text("Setup")'))
      .toBeVisible();
  });

  test('initializes the system', async ({ page }) => {
    await page.goto('/');
    await page.fill('input[type="text"]', 'Alice Admin');
    await page.fill('input[type="email"]', 'alice@example.com');
    await page.click('button:has-text("Initialize System")');

    await expect(page.locator('.message.success'))
      .toHaveText(/System initialized/);
    await expect(page.locator('h2')).toHaveText('Accounts');
  });

  // --- Accounts ---

  test('accounts page shows the admin', async ({ page }) => {
    await gotoReady(page, 'Accounts');
    await expect(page.locator('h2')).toHaveText('Accounts');

    const table = page.locator('.table');
    await expect(table).toBeVisible();
    await expect(table.locator('td:has-text("Alice Admin")'))
      .toBeVisible();
    await expect(table.locator('td.role:has-text("admin")'))
      .toBeVisible();
  });

  test('creates a cashier account', async ({ page }) => {
    await gotoReady(page, 'Create Account');
    await expect(page.locator('h2')).toHaveText('Create Account');

    await page.fill('input[type="text"]', 'Bob Cashier');
    await page.fill('input[type="email"]', 'bob@example.com');
    await page.selectOption('select', 'cashier');
    await page.click('.form button[type="submit"]');

    await expect(page.locator('.message.success'))
      .toHaveText(/Account created/);
  });

  test('creates a manager account', async ({ page }) => {
    await gotoReady(page, 'Create Account');
    await expect(page.locator('h2')).toHaveText('Create Account');

    await page.fill('input[type="text"]', 'Carol Manager');
    await page.fill('input[type="email"]', 'carol@example.com');
    await page.selectOption('select', 'manager');
    await page.click('.form button[type="submit"]');

    await expect(page.locator('.message.success'))
      .toHaveText(/Account created/);
  });

  test('accounts page lists all three accounts', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const rows = page.locator('.table tbody tr');
    await expect(rows).toHaveCount(3);
    await expect(page.locator('td:has-text("Alice Admin")'))
      .toBeVisible();
    await expect(page.locator('td:has-text("Bob Cashier")'))
      .toBeVisible();
    await expect(page.locator('td:has-text("Carol Manager")'))
      .toBeVisible();
  });

  test('disables a cashier account', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const bobRow = page.locator('tr', {
      has: page.locator('td:has-text("Bob Cashier")')
    });
    await bobRow.locator('button:has-text("Disable")').click();

    await expect(page.locator('.message.success'))
      .toHaveText(/Account disabled/);
    await expect(bobRow.locator('.badge.disabled'))
      .toBeVisible();
  });

  test('re-enables a disabled account', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const bobRow = page.locator('tr', {
      has: page.locator('td:has-text("Bob Cashier")')
    });
    await bobRow.locator('button:has-text("Enable")').click();

    await expect(page.locator('.message.success'))
      .toHaveText(/Account enabled/);
    await expect(bobRow.locator('.badge.active'))
      .toBeVisible();
  });

  test('admin account has no disable button', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const adminRow = page.locator('tr', {
      has: page.locator('td:has-text("Alice Admin")')
    });
    await expect(adminRow.locator('button')).toHaveCount(0);
  });

  // --- Projects ---

  test('navigates to projects page', async ({ page }) => {
    await gotoReady(page, 'Projects');

    await expect(page.locator('h2')).toHaveText('Projects');
    await expect(page.locator('button:has-text("New Project")'))
      .toBeVisible();
  });

  test('creates a project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('button:has-text("New Project")');

    await expect(page.locator('h2')).toHaveText('Create Project');
    await page.fill('input[type="text"]', 'Alpha Project');
    await page.click('.form button[type="submit"]');

    await expect(page.locator('.message.success'))
      .toHaveText(/Project created/);
  });

  test('creates a second project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('button:has-text("New Project")');

    await page.fill('input[type="text"]', 'Beta Project');
    await page.click('.form button[type="submit"]');

    await expect(page.locator('.message.success'))
      .toHaveText(/Project created/);
  });

  test('projects page lists both projects', async ({ page }) => {
    await gotoReady(page, 'Projects');

    const rows = page.locator('.table tbody tr');
    await expect(rows).toHaveCount(2);
    await expect(page.locator('td:has-text("Alpha Project")'))
      .toBeVisible();
    await expect(page.locator('td:has-text("Beta Project")'))
      .toBeVisible();
  });

  // --- Project detail / members ---

  test('clicks project name to view details', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('h2')).toHaveText('Alpha Project');
    await expect(page.locator('text=No members yet'))
      .toBeVisible();
  });

  test('adds a member to the project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('h3:has-text("Add Member")'))
      .toBeVisible();

    // Wait for accounts to load in dropdown
    await expect(page.locator('.member-add select option'))
      .not.toHaveCount(1, { timeout: 5000 });

    await page.selectOption('.member-add select',
      { label: 'Bob Cashier (bob@example.com)' });
    await page.click('.member-add button:has-text("Add")');

    await expect(page.locator('.message.success'))
      .toHaveText(/Member added/);

    const memberRows = page.locator('.table tbody tr');
    await expect(memberRows).toHaveCount(1);
  });

  test('adds another member to the project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('h3:has-text("Add Member")'))
      .toBeVisible();

    await expect(page.locator('.member-add select option'))
      .not.toHaveCount(1, { timeout: 5000 });

    await page.selectOption('.member-add select',
      { label: 'Carol Manager (carol@example.com)' });
    await page.click('.member-add button:has-text("Add")');

    await expect(page.locator('.message.success'))
      .toHaveText(/Member added/);

    const memberRows = page.locator('.table tbody tr');
    await expect(memberRows).toHaveCount(2);
  });

  test('removes a member from the project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    const memberRows = page.locator('.table tbody tr');
    await expect(memberRows).toHaveCount(2);

    await memberRows.first()
      .locator('button:has-text("Remove")').click();

    await expect(page.locator('.message.success'))
      .toHaveText(/Member removed/);
  });

  test('back button returns to projects list', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('h2')).toHaveText('Alpha Project');
    await page.click('button:has-text("Back")');

    await expect(page.locator('h2')).toHaveText('Projects');
  });

  test('archives a project', async ({ page }) => {
    await gotoReady(page, 'Projects');

    const betaRow = page.locator('tr', {
      has: page.locator('td:has-text("Beta Project")')
    });
    await betaRow.locator('button:has-text("Archive")').click();

    await expect(page.locator('.message.success'))
      .toHaveText(/Project archived/);
    await expect(betaRow.locator('.badge.archived'))
      .toBeVisible();
    await expect(betaRow.locator('button:has-text("Archive")'))
      .toHaveCount(0);
  });
});
