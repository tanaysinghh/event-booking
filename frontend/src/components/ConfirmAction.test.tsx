import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { ConfirmAction } from './ConfirmAction'

test('the question is announced with the choices: focus lands in a group named by it', async () => {
  render(<ConfirmAction label="Delete" prompt="Delete Coldplay Live?" keepLabel="Keep event" confirmLabel="Yes, delete" onConfirm={vi.fn()} />)

  await userEvent.click(screen.getByRole('button', { name: 'Delete' }))

  const question = screen.getByRole('group', { name: 'Delete Coldplay Live?' })
  expect(screen.getByRole('button', { name: 'Keep event' })).toHaveFocus()
  expect(question).toContainElement(document.activeElement as HTMLElement)
})
