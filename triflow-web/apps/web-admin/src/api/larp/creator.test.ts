import { beforeEach, describe, expect, it, vi } from 'vitest';

const post = vi.fn();

vi.mock('#/api/request', () => ({
  requestClient: {
    post,
  },
}));

describe('larp creator api', () => {
  beforeEach(() => {
    post.mockReset();
    post.mockResolvedValue({});
  });

  it('uses an extended timeout for ai assist tasks', async () => {
    const { createAiAssistTask } = await import('./creator');

    await createAiAssistTask({
      assistType: 'REWRITE_SETTING',
      instruction: '补剧情',
      scriptId: '1',
      scriptVersionId: '1',
      worldType: '架空古风',
    });

    expect(post).toHaveBeenCalledWith(
      '/larp/creator/ai-assist/tasks',
      expect.objectContaining({
        assistType: 'REWRITE_SETTING',
      }),
      expect.objectContaining({
        timeout: 60_000,
      }),
    );
  });
});
