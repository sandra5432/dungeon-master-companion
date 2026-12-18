const { test: base, expect } = require('@playwright/test');
const { loginAsAdmin, ADMIN_HEADERS, USER_HEADERS } = require('./helpers');

const test = base.extend({
  lab: async ({ request, page }, use) => {
    const prefix = 'fx' + Math.random().toString(36).slice(2, 10);
    const cleanup = [];
    const errors = [];
    const expectedErrors = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => {
      if (message.type() !== 'error') return;
      const expected = expectedErrors.findIndex(match=>match(message));
      if (expected >= 0) expectedErrors.splice(expected,1);
      else errors.push(message.text());
    });
    page.on('requestfailed', req => {
      if (!req.failure()?.errorText.includes('ERR_ABORTED')) errors.push(req.method()+' '+new URL(req.url()).pathname);
    });
    async function api(method, path, data, headers = ADMIN_HEADERS, status) {
      const r = await request.fetch('/api/' + path, { method, headers: { Cookie: '', ...headers }, data });
      if (status) return expect(r.status(), path).toBe(status);
      expect(r.ok(), method + ' ' + path + ' ' + (await r.text()).slice(0,200)).toBeTruthy();
      return (await r.text()) ? r.json() : null;
    }
    const add = async (path, data) => {
      const obj = await api('POST', path, data);
      cleanup.push(path + '/' + obj.id);
      return obj;
    };
    const login = async () => { await page.goto('/'); await loginAsAdmin(page); };
    const open = async (world, tab) => {
      await page.goto('/');
      await page.getByRole('button', { name: new RegExp(world.name) }).first().click();
      await page.click('#tab-' + tab);
      await expect(page.locator('#page-' + tab)).toBeVisible();
      if (tab==='wiki') await page.waitForLoadState('networkidle');
    };
    try { await use({ prefix, api, add, login, open, cleanup, expectedErrors }); }
    finally {
      expect.soft(errors).toEqual([]);
      for (const path of cleanup.reverse()) {
        const res = await request.delete('/api/' + path, { headers: ADMIN_HEADERS });
        expect.soft([200,204,404], path).toContain(res.status());
      }
    }
  }
});
module.exports = { test, expect, USER_HEADERS };
