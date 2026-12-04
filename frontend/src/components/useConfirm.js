import { useCallback, useState } from 'react'

// Asks the user to confirm an action with <ConfirmDialog>, as a promise:
//   const { confirm, request, answer } = useConfirm()
//   if (await confirm({ title, message })) { ...delete... }
//   <ConfirmDialog request={request} onAnswer={answer} />
// It replaces window.confirm, which browsers can block without showing anything (it then answers
// "no" at once), so a Delete button could silently do nothing.
export function useConfirm() {
  const [request, setRequest] = useState(null)

  const confirm = useCallback((options) => new Promise((resolve) => setRequest({ ...options, resolve })), [])

  const answer = useCallback(
    (confirmed) => {
      request?.resolve(confirmed)
      setRequest(null)
    },
    [request],
  )

  return { confirm, request, answer }
}
