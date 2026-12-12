import { Route, Routes } from 'react-router'
import { LoginPage } from './auth/LoginPage'
import { RegisterPage } from './auth/RegisterPage'
import { RequireAdmin } from './auth/RequireAdmin'
import { RequireAuth } from './auth/RequireAuth'
import { NewEventPage } from './admin/NewEventPage'
import { AppShell } from './components/AppShell'
import { EventsPage } from './events/EventsPage'

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route path="/" element={<EventsPage />} />
          <Route element={<RequireAdmin />}>
            <Route path="/admin/events/new" element={<NewEventPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
