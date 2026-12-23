import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { demoUser, feslegen, mockApi, renderApp, signIn } from '../test/utils';
import type { PlantWithPlan, Question } from '../types';

const plant = (id: number, name: string): PlantWithPlan => ({
  plant: {
    id, name, species: null, wateringIntervalDays: 2, outdoor: false, lastWatered: '2026-12-20',
    fertilizingIntervalDays: null, lastFertilized: null, speciesId: 1, health: 'HEALTHY', photoUpdatedAt: null,
  },
  plan: { nextWatering: '2026-12-22', reason: 'Normal sulama takvimi', cause: 'NORMAL' },
  fertilizing: null,
});

const waiting: Question = {
  id: 7, plantId: 5, plantName: 'Fesleğen', body: 'Yaprakları sarardı', createdAt: '2026-12-20T10:00:00Z', gardenerName: null,
  diagnosis: null, answer: null, suggestedIntervalDays: null, currentIntervalDays: 2, answeredAt: null, seenAt: null, appliedAt: null,
};
const answered: Question = {
  ...waiting, gardenerName: 'Bahçıvan Ali', diagnosis: 'Fazla sulama', answer: 'Toprak kurumadan sulamayın.',
  suggestedIntervalDays: 5, answeredAt: '2026-12-21T09:00:00Z',
};

const base = {
  'GET /api/auth/me': { body: demoUser },
  'GET /api/species': { body: [feslegen] },
};

describe('Bahçıvana sor', () => {
  it('seçilen bitki için soru gönderir; bitki veya soru eksikse göndermez', async () => {
    signIn();
    const questions: Question[] = [];
    const fetchMock = mockApi({
      ...base,
      'GET /api/plants': { body: [plant(5, 'Fesleğen'), plant(6, 'Nane')] },
      'GET /api/questions': () => ({ body: questions }),
      'POST /api/plants/5/questions': () => {
        questions.push(waiting);
        return { status: 201, body: waiting };
      },
    });
    renderApp('/sorular');

    await userEvent.click(await screen.findByTestId('ask-submit'));
    expect(screen.getByTestId('ask-error')).toHaveTextContent('Önce hangi bitki için sorduğunuzu seçin');
    await userEvent.click(screen.getByTestId('ask-plant-5'));
    await userEvent.click(screen.getByTestId('ask-submit'));
    expect(screen.getByTestId('ask-error')).toHaveTextContent('Sorunuzu yazın');
    // Kullanıcı neyin paylaşıldığını göndermeden önce görür
    expect(screen.getByTestId('ask-privacy')).toHaveTextContent('E-postanız ve notlarınız paylaşılmaz');

    await userEvent.type(screen.getByTestId('ask-body'), 'Yaprakları sarardı');
    await userEvent.click(screen.getByTestId('ask-submit'));

    expect(await screen.findByTestId('question-status')).toHaveTextContent('Yanıt bekliyor');
    const posts = fetchMock.mock.calls.filter(([, init]) => init?.method === 'POST');
    expect(posts).toHaveLength(1);
    expect(JSON.parse(String(posts[0][1]?.body))).toEqual({ body: 'Yaprakları sarardı' });
    // Aynı bitki için yanıt gelmeden ikinci soru sorulamaz
    expect(screen.getByTestId('ask-plant-5')).toBeDisabled();
  });

  it('bitki sayfasından gelince o bitki seçilidir', async () => {
    signIn();
    mockApi({ ...base, 'GET /api/plants': { body: [plant(5, 'Fesleğen'), plant(6, 'Nane')] }, 'GET /api/questions': { body: [] } });
    renderApp('/sorular?bitki=6');
    expect(await screen.findByTestId('ask-plant-6')).toBeChecked();
  });

  it('yanıtı gösterir, okundu sayar ve öneriyi uygular', async () => {
    signIn();
    let current = answered;
    const fetchMock = mockApi({
      ...base,
      'GET /api/plants': { body: [plant(5, 'Fesleğen')] },
      'GET /api/questions': () => ({ body: [current] }),
      'POST /api/questions/seen': { status: 204 },
      'POST /api/questions/7/apply': () => {
        current = { ...answered, seenAt: '2026-12-21T10:00:00Z', appliedAt: '2026-12-21T10:00:00Z', currentIntervalDays: 5 };
        return { body: current };
      },
    });
    renderApp('/sorular');

    expect(await screen.findByTestId('answer')).toHaveTextContent('Fazla sulama');
    expect(screen.getByTestId('suggestion')).toHaveTextContent('Şu anki planınız: 2 günde bir');
    await waitFor(() => expect(fetchMock.mock.calls.some(([url]) => String(url) === '/api/questions/seen')).toBe(true));

    await userEvent.click(screen.getByTestId('apply-suggestion'));

    expect(await screen.findByText('Fesleğen artık 5 günde bir sulanacak')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByTestId('question-status')).toHaveTextContent('Öneri uygulandı'));
    expect(screen.queryByTestId('apply-suggestion')).not.toBeInTheDocument();
  });

  it('okunmamış yanıt başka sayfada bildirim olarak görünür', async () => {
    signIn();
    mockApi({ ...base, 'GET /api/plants': { body: [plant(5, 'Fesleğen')] }, 'GET /api/questions': { body: [answered] }, 'POST /api/questions/seen': { status: 204 } });
    renderApp('/bitkiler');

    const notice = await screen.findByTestId('answer-notice');
    expect(notice).toHaveTextContent('Fesleğen için bahçıvandan yanıt geldi');
    expect(screen.getByTestId('unread-count')).toHaveTextContent('1');
    await userEvent.click(notice);
    expect(await screen.findByTestId('answer')).toBeInTheDocument();
    expect(screen.queryByTestId('answer-notice')).not.toBeInTheDocument();
  });
});
