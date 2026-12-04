import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'

// Home page. The upcoming assessments are added here with the calendar page (L6).
export default function HomePage() {
  const { account } = useAuth()

  return (
    <>
      <h1>Welcome, {account.displayName}</h1>
      <section>
        <p>
          Go to the <Link to="/students">students</Link> or the <Link to="/projects">projects</Link>.
        </p>
      </section>
    </>
  )
}
