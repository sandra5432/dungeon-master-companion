const { test, expect } = require('@playwright/test');
const current = require('./helpers');
const legacy = require('../backend/src/test/e2e/helpers');

for (const [name, helpers] of [['root', current], ['backend', legacy]]) {
  test(`${name} idea fixtures create and clean up image attachments`, async ({ request }) => {
    const title = `Fixture-Cleanup-${name}-${Date.now()}`;
    let idea;
    try {
      idea = await helpers.createTestIdea(request, 1, { title });
      const upload = await request.post(`/api/ideas/${idea.id}/images`, {
        headers: { Authorization: helpers.ADMIN_HEADERS.Authorization },
        multipart: { file: {
          name: 'test.webp',
          mimeType: 'image/webp',
          buffer: Buffer.from('UklGRiQAAABXRUJQVlA4IBgAAAAwAQCdASoEAAQAAgA0JaQAA3AA/vv9UAA=', 'base64'),
        } },
      });
      expect(upload.status()).toBe(201);
      await helpers.deleteTestIdea(request, 1, idea.id);
      const response = await request.get('/api/ideas', { headers: helpers.ADMIN_HEADERS });
      expect(response.ok()).toBe(true);
      expect((await response.json()).filter(i => i.title === title)).toEqual([]);
    } finally {
      if (idea) await helpers.deleteTestIdea(request, 1, idea.id);
    }
  });
}
