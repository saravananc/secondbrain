import { classify } from '../src/domain/classify';

describe('classify', () => {
  it('classifies a YouTube watch URL without caption', () => {
    const res = classify({
      text: 'https://youtu.be/OP3dA2GcAh8?si=tracking',
    });
    expect(res).toEqual({
      type: 'youtube',
      tag: 'YouTube',
      title: 'YouTube video',
      content: 'https://www.youtube.com/watch?v=OP3dA2GcAh8',
      sourceRef: 'https://www.youtube.com/watch?v=OP3dA2GcAh8',
    });
  });

  it('classifies a YouTube Short with caption truncated to 80 chars', () => {
    const longCaption =
      'Amazing deep-dive into building personal knowledge systems in React Native and Expo today!';
    const res = classify({
      text: `${longCaption} https://www.youtube.com/shorts/AbC123xyz?si=1`,
    });
    expect(res.type).toBe('youtube');
    expect(res.tag).toBe('YouTube');
    expect(res.title.length).toBeLessThanOrEqual(80);
    expect(res.title).toBe(longCaption.slice(0, 80).trimEnd());
    expect(res.content).toBe('https://www.youtube.com/shorts/AbC123xyz');
    expect(res.sourceRef).toBe('https://www.youtube.com/shorts/AbC123xyz');
  });

  it('classifies a YouTube Short without caption as "YouTube Short"', () => {
    const res = classify({
      text: 'https://www.youtube.com/shorts/AbC123xyz',
    });
    expect(res.title).toBe('YouTube Short');
  });

  it('classifies an Instagram Reel URL with and without caption', () => {
    const withoutCaption = classify({
      text: 'https://www.instagram.com/reel/C8ReelCode/?igsh=abc',
    });
    expect(withoutCaption).toEqual({
      type: 'reel',
      tag: 'Reels',
      title: 'Instagram Reel',
      content: 'https://www.instagram.com/reel/C8ReelCode/',
      sourceRef: 'https://www.instagram.com/reel/C8ReelCode/',
    });

    const withCaption = classify({
      text: 'Morning stretch routine https://www.instagram.com/reels/C8ReelCode/',
    });
    expect(withCaption.type).toBe('reel');
    expect(withCaption.title).toBe('Morning stretch routine');
  });

  it('classifies an image URI as screenshot', () => {
    const fixedDate = new Date('2026-11-25T10:30:00.000Z');
    const res = classify({
      imageUri: 'file:///app/documents/screenshots/123.png',
      mimeType: 'image/png',
      now: fixedDate,
    });
    expect(res.type).toBe('screenshot');
    expect(res.tag).toBe('Screenshot');
    expect(res.title.startsWith('Screenshot · ')).toBe(true);
    expect(res.content).toBe('file:///app/documents/screenshots/123.png');
    expect(res.sourceRef).toBeNull();
  });

  it('classifies other URLs as note with hostname title and tag Shared', () => {
    const raw = 'Great read: https://www.medium.com/design/systems-thinking';
    const res = classify({ text: raw });
    expect(res).toEqual({
      type: 'note',
      tag: 'Shared',
      title: 'medium.com',
      content: raw,
      sourceRef: null,
    });
  });

  it('classifies plain text using Shared for share sheet and Note for manual capture', () => {
    const body = 'First line of my note\nSecond line details';
    const shared = classify({ text: body });
    expect(shared).toEqual({
      type: 'note',
      tag: 'Shared',
      title: 'First line of my note',
      content: body,
      sourceRef: null,
    });

    const manual = classify({ text: body, isManual: true });
    expect(manual).toEqual({
      type: 'note',
      tag: 'Note',
      title: 'First line of my note',
      content: body,
      sourceRef: null,
    });
  });
});
