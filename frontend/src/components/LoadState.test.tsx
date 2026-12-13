import { render, screen } from '@testing-library/react'
import { expect, test } from 'vitest'
import { Loading } from './LoadState'

test('loading shows placeholder tickets to the eye and a status to screen readers', () => {
  render(<Loading label="Loading events…" />)

  expect(screen.getByRole('status')).toHaveTextContent('Loading events…')
  const placeholders = screen.getAllByTestId('skeleton-ticket')
  expect(placeholders.length).toBeGreaterThan(1)
  for (const placeholder of placeholders) expect(placeholder.closest('[aria-hidden="true"]')).not.toBeNull()
})
