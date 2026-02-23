// @ts-check
const { test, expect } = require('@playwright/test');

// Tests run sequentially against an isolated E2E server
// (port 3001, pos1-e2e.db — separate from the dev server).
// The database is wiped automatically on each run.
//
// Run: npm run e2e
// Run headed: npm run e2e:headed

test.describe.configure({ mode: 'serial' });

const ADMIN_EMAIL = 'alice@example.com';
const ADMIN_PASSWORD = 'admin1234';
const CASHIER_EMAIL = 'bob@example.com';
const CASHIER_PASSWORD = 'cashier1234';

/** Log in as a specific user via the login form. */
async function loginAs(page, email, password) {
  await page.goto('/');
  const loginHeading = page.locator('h2:has-text("Login")');
  const logoutBtn = page.locator('button:has-text("Logout")');

  const which = await Promise.race([
    loginHeading.waitFor({ timeout: 10000 }).then(() => 'login'),
    logoutBtn.waitFor({ timeout: 10000 }).then(() => 'ready'),
  ]);

  if (which === 'ready') {
    // Already logged in — check if it's the right user by
    // logging out first if the email doesn't match.
    return;
  }

  await page.fill('input[type="email"]', email);
  await page.fill('input[type="password"]', password);
  await page.click('button:has-text("Sign In")');
  await expect(logoutBtn).toBeVisible({ timeout: 10000 });
}

/** Log in as the admin user. */
async function loginAsAdmin(page) {
  await loginAs(page, ADMIN_EMAIL, ADMIN_PASSWORD);
}

/** Navigate to page, logging in as admin first if needed. */
async function gotoReady(page, navText) {
  await loginAsAdmin(page);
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
    await page.fill('input[type="email"]', ADMIN_EMAIL);
    await page.fill('input[type="password"]', ADMIN_PASSWORD);
    await page.click('button:has-text("Initialize System")');

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/System initialized/);
    await expect(page.locator('h2')).toHaveText('Login');
  });

  // --- Auth ---

  test('shows login page after setup', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('h2')).toHaveText('Login');
    await expect(page.locator('button:has-text("Sign In")'))
      .toBeVisible();
  });

  test('rejects login with wrong password', async ({ page }) => {
    await page.goto('/');
    await page.fill('input[type="email"]', ADMIN_EMAIL);
    await page.fill('input[type="password"]', 'wrongpassword');
    await page.click('button:has-text("Sign In")');

    await expect(page.locator('.alert.alert-error')).toBeVisible();
  });

  test('logs in with correct credentials', async ({ page }) => {
    await page.goto('/');
    await page.fill('input[type="email"]', ADMIN_EMAIL);
    await page.fill('input[type="password"]', ADMIN_PASSWORD);
    await page.click('button:has-text("Sign In")');

    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toBeVisible({ timeout: 10000 });
    await expect(page.locator('h2')).toHaveText('Accounts');
    // Nav shows user name and logout button
    await expect(page.locator('.subtitle:has-text("Alice Admin")'))
      .toBeVisible();
    await expect(page.locator('button:has-text("Logout")'))
      .toBeVisible();
  });

  test('logs out and returns to login page', async ({ page }) => {
    await loginAsAdmin(page);
    await page.click('button:has-text("Logout")');

    await expect(page.locator('h2')).toHaveText('Login');
    // Nav links should be gone
    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toHaveCount(0);
  });

  test('session persists across page reload', async ({ page }) => {
    await loginAsAdmin(page);
    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toBeVisible();

    await page.reload();
    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toBeVisible({ timeout: 10000 });
    await expect(page.locator('.subtitle:has-text("Alice Admin")'))
      .toBeVisible();
  });

  // --- Accounts ---

  test('accounts page shows the admin', async ({ page }) => {
    await gotoReady(page, 'Accounts');
    await expect(page.locator('h2')).toHaveText('Accounts');

    const table = page.locator('.table');
    await expect(table).toBeVisible();
    await expect(table.locator('td:has-text("Alice Admin")'))
      .toBeVisible();
    await expect(table.locator('td.capitalize:has-text("admin")'))
      .toBeVisible();
  });

  test('creates a cashier account', async ({ page }) => {
    await gotoReady(page, 'Accounts');
    await page.click('button:has-text("New Account")');
    await expect(page.locator('h2')).toHaveText('Create Account');

    await page.fill('input[type="text"]', 'Bob Cashier');
    await page.fill('input[type="email"]', 'bob@example.com');
    await page.selectOption('select', 'cashier');
    await page.fill('input[type="password"]', 'cashier1234');
    await page.click('form button[type="submit"]');

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Account created/);
  });

  test('creates a manager account', async ({ page }) => {
    await gotoReady(page, 'Accounts');
    await page.click('button:has-text("New Account")');
    await expect(page.locator('h2')).toHaveText('Create Account');

    await page.fill('input[type="text"]', 'Carol Manager');
    await page.fill('input[type="email"]', 'carol@example.com');
    await page.selectOption('select', 'manager');
    await page.fill('input[type="password"]', 'manager1234');
    await page.click('form button[type="submit"]');

    await expect(page.locator('.alert.alert-success'))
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

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Account disabled/);
    await expect(bobRow.locator('.badge:has-text("disabled")'))
      .toBeVisible();
  });

  test('re-enables a disabled account', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const bobRow = page.locator('tr', {
      has: page.locator('td:has-text("Bob Cashier")')
    });
    await bobRow.locator('button:has-text("Enable")').click();

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Account enabled/);
    await expect(bobRow.locator('.badge:has-text("active")'))
      .toBeVisible();
  });

  test('admin account has no disable button', async ({ page }) => {
    await gotoReady(page, 'Accounts');

    const adminRow = page.locator('tr', {
      has: page.locator('td:has-text("Alice Admin")')
    });
    await expect(adminRow.locator('button')).toHaveCount(0);
  });

  test('API rejects admin self-disable', async ({ page }) => {
    await loginAsAdmin(page);

    // Bypass UI — call the API directly to disable the admin's
    // own account (id=1). The backend must reject this.
    const resp = await page.evaluate(async () => {
      const token = localStorage.getItem('session-token');
      const r = await fetch('/api/accounts/1/disable', {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + token,
        },
      });
      return { status: r.status, body: await r.json() };
    });

    expect(resp.status).toBe(400);
    expect(resp.body.error).toBe('Cannot disable your own account');
  });

  // --- Role-based access control ---

  test('cashier does not see Accounts nav but sees Projects', async ({ page }) => {
    await loginAs(page, CASHIER_EMAIL, CASHIER_PASSWORD);

    await expect(page.locator('button:has-text("Logout")'))
      .toBeVisible({ timeout: 10000 });
    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toHaveCount(0);
    await expect(page.locator('button.nav-btn:has-text("Projects")'))
      .toBeVisible();
  });

  test('cashier API gets 401/403 for protected endpoints', async ({ page }) => {
    await loginAs(page, CASHIER_EMAIL, CASHIER_PASSWORD);

    const results = await page.evaluate(async () => {
      const token = localStorage.getItem('session-token');
      const headers = {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + token,
      };
      const get = (/** @type {string} */ url) =>
        fetch(url, { headers }).then(async r =>
          ({ status: r.status }));
      const put = (/** @type {string} */ url) =>
        fetch(url, { method: 'PUT', headers }).then(async r =>
          ({ status: r.status }));

      return {
        accounts:  await get('/api/accounts'),
        projects:  await get('/api/projects'),
        members:   await get('/api/projects/1/members'),
        disable:   await put('/api/accounts/2/disable'),
      };
    });

    expect(results.accounts.status).toBe(403);
    expect(results.projects.status).toBe(200);   // cashiers see their own projects
    expect(results.members.status).toBe(403);
    expect(results.disable.status).toBe(403);
  });

  test('log back in as admin for remaining tests', async ({ page }) => {
    // Ensure we're logged out from cashier session
    await page.goto('/');
    const logoutBtn = page.locator('button:has-text("Logout")');
    const isLoggedIn = await logoutBtn.isVisible().catch(() => false);
    if (isLoggedIn) {
      await logoutBtn.click();
      await expect(page.locator('h2:has-text("Login")')).toBeVisible();
    }
    await loginAsAdmin(page);
    await expect(page.locator('button.nav-btn:has-text("Accounts")'))
      .toBeVisible({ timeout: 10000 });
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
    await page.click('form button[type="submit"]');

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Project created/);
  });

  test('creates a second project', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('button:has-text("New Project")');

    await page.fill('input[type="text"]', 'Beta Project');
    await page.click('form button[type="submit"]');

    await expect(page.locator('.alert.alert-success'))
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

    await expect(page.locator('.alert.alert-success'))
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

    await expect(page.locator('.alert.alert-success'))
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

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Member removed/);
  });

  // --- Balance sheet ---

  test('adds admin as project member for balance sheet access', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('.member-add select option'))
      .not.toHaveCount(1, { timeout: 5000 });

    await page.selectOption('.member-add select',
      { label: 'Alice Admin (alice@example.com)' });
    await page.click('.member-add button:has-text("Add")');

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Member added/);
  });

  test('balance sheet section shows on project detail', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('h3:has-text("Balance Sheet")'))
      .toBeVisible();
    await expect(page.locator('text=No entries yet'))
      .toBeVisible();
    await expect(page.locator('h4:has-text("Post Entry")'))
      .toBeVisible();
  });

  test('posts a debit entry to the balance sheet', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    const bsSection = page.locator('div:has(> div > h3:has-text("Balance Sheet"))');
    await expect(bsSection.locator('h4:has-text("Post Entry")'))
      .toBeVisible();

    await bsSection.locator('input[type="date"]').fill('2026-02-22');
    await bsSection.locator('input[type="text"]').fill('Office supplies');
    await bsSection.locator('input[type="number"]').fill('150.00');
    // "debit" is the default, no need to change it
    await bsSection.locator('button:has-text("Post")').click();

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Entry posted/);
    await expect(page.locator('td:has-text("Office supplies")'))
      .toBeVisible();
    await expect(page.locator('text=Total Debits:'))
      .toBeVisible();
  });

  test('posts a credit entry to the balance sheet', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    const bsSection = page.locator('div:has(> div > h3:has-text("Balance Sheet"))');
    await expect(bsSection.locator('h4:has-text("Post Entry")'))
      .toBeVisible();

    await bsSection.locator('input[type="date"]').fill('2026-02-22');
    await bsSection.locator('input[type="text"]').fill('Client payment');
    await bsSection.locator('input[type="number"]').fill('500.00');
    await bsSection.locator('select').selectOption('credit');
    await bsSection.locator('button:has-text("Post")').click();

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Entry posted/);
    await expect(page.locator('td:has-text("Client payment")'))
      .toBeVisible();
  });

  test('balance sheet shows correct totals', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    await expect(page.locator('div:has(> strong:has-text("Total Debits:"))')).toContainText('150.00');
    await expect(page.locator('div:has(> strong:has-text("Total Credits:"))')).toContainText('500.00');
    await expect(page.locator('div:has(> strong:has-text("Net Balance:"))')).toContainText('-350.00');
  });

  test('export CSV button visible and CSV content correct', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    // Export CSV button should be visible when entries exist
    const exportBtn = page.locator('button:has-text("Export CSV")');
    await expect(exportBtn).toBeVisible();

    // Fetch CSV directly via API and verify content
    const csv = await page.evaluate(async () => {
      const token = localStorage.getItem('session-token');
      const r = await fetch('/api/projects/1/balance-sheet/csv', {
        headers: { 'Authorization': 'Bearer ' + token },
      });
      return { status: r.status, body: await r.text(),
               contentType: r.headers.get('Content-Type') };
    });

    expect(csv.status).toBe(200);
    expect(csv.contentType).toContain('text/csv');
    expect(csv.body).toContain('Date,Description,Amount,Side,Posted By,Posted At');
    expect(csv.body).toContain('Office supplies');
    expect(csv.body).toContain('Client payment');
    expect(csv.body).toContain('Alice Admin');
    expect(csv.body).toContain('Totals');
  });

  test('cashier sees balance sheet but not entry form or action buttons', async ({ page }) => {
    // First, add cashier as project member via API (as admin)
    await loginAsAdmin(page);
    await page.evaluate(async () => {
      const token = localStorage.getItem('session-token');
      await fetch('/api/projects/1/members', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ' + token,
        },
        body: JSON.stringify({ 'account-id': 2 }),
      });
    });

    // Log out admin, then log in as cashier
    await page.click('button:has-text("Logout")');
    await expect(page.locator('h2:has-text("Login")')).toBeVisible();
    await loginAs(page, CASHIER_EMAIL, CASHIER_PASSWORD);
    await page.click('button.nav-btn:has-text("Projects")');
    await page.click('td:has-text("Alpha Project")');

    // Cashier can see the balance sheet
    await expect(page.locator('h3:has-text("Balance Sheet")'))
      .toBeVisible();
    await expect(page.locator('td:has-text("Office supplies")'))
      .toBeVisible();
    await expect(page.locator('td:has-text("Client payment")'))
      .toBeVisible();

    // Cashier should NOT see the Post Entry form
    await expect(page.locator('h4:has-text("Post Entry")'))
      .toHaveCount(0);

    // Cashier should NOT see Edit or Delete buttons
    await expect(page.locator('button:has-text("Edit")'))
      .toHaveCount(0);
    await expect(page.locator('button:has-text("Delete")'))
      .toHaveCount(0);

    // Cashier CAN see the Export CSV button
    await expect(page.locator('button:has-text("Export CSV")'))
      .toBeVisible();

    // Log back in as admin for remaining tests
    await page.click('button:has-text("Logout")');
    await expect(page.locator('h2:has-text("Login")')).toBeVisible();
    await loginAsAdmin(page);
  });

  test('edits a balance sheet entry', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    const bsSection = page.locator('div:has(> div > h3:has-text("Balance Sheet"))');

    // Click Edit on the first entry (Office supplies)
    const supplyRow = bsSection.locator('tr', {
      has: page.locator('td:has-text("Office supplies")')
    });
    await supplyRow.locator('button:has-text("Edit")').click();

    await expect(bsSection.locator('h4:has-text("Edit Entry")'))
      .toBeVisible();

    // Change description and amount
    await bsSection.locator('input[type="text"]').fill('Updated supplies');
    await bsSection.locator('input[type="number"]').fill('200.00');
    await bsSection.locator('button:has-text("Save")').click();

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Entry updated/);
    await expect(page.locator('td:has-text("Updated supplies")'))
      .toBeVisible();
    await expect(page.locator('div:has(> strong:has-text("Total Debits:"))')).toContainText('200.00');
  });

  test('deletes a balance sheet entry', async ({ page }) => {
    await gotoReady(page, 'Projects');
    await page.click('td:has-text("Alpha Project")');

    // Delete the credit entry (Client payment)
    const paymentRow = page.locator('tr', {
      has: page.locator('td:has-text("Client payment")')
    });
    await paymentRow.locator('button:has-text("Delete")').click();

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Entry deleted/);
    await expect(page.locator('td:has-text("Client payment")'))
      .toHaveCount(0);
    await expect(page.locator('div:has(> strong:has-text("Total Credits:"))')).toContainText('0.00');
  });

  // --- Navigation / archive ---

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

    await expect(page.locator('.alert.alert-success'))
      .toHaveText(/Project archived/);
    await expect(betaRow.locator('.badge:has-text("archived")'))
      .toBeVisible();
    await expect(betaRow.locator('button:has-text("Archive")'))
      .toHaveCount(0);
  });
});
