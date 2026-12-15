import { Form } from 'react-bootstrap'

/** Name, city, links and notes. Shared by the Create page and the Sources step. */
export function BasicsFields({ value, onChange, fieldErrors = {}, disabled }) {
  const set = (key) => (e) => onChange({ ...value, [key]: e.target.value })
  return (
    <div className="row g-3">
      <Form.Group className="col-md-7" controlId="businessName">
        <Form.Label>Business name</Form.Label>
        <Form.Control value={value.businessName} onChange={set('businessName')} disabled={disabled}
          isInvalid={!!fieldErrors.businessName} maxLength={200} required autoComplete="organization"
          placeholder="Rosa Bakery" />
        <Form.Control.Feedback type="invalid">{fieldErrors.businessName}</Form.Control.Feedback>
        <Form.Text>Used exactly as you type it, everywhere on the site.</Form.Text>
      </Form.Group>
      <Form.Group className="col-md-5" controlId="city">
        <Form.Label>City</Form.Label>
        <Form.Control value={value.city} onChange={set('city')} disabled={disabled}
          isInvalid={!!fieldErrors.city} maxLength={120} required autoComplete="address-level2" placeholder="Bristol" />
        <Form.Control.Feedback type="invalid">{fieldErrors.city}</Form.Control.Feedback>
      </Form.Group>
    </div>
  )
}

export function ExtrasFields({ value, onChange, fieldErrors = {}, disabled }) {
  const set = (key) => (e) => onChange({ ...value, [key]: e.target.value })
  const linkCount = value.links.split('\n').filter((l) => l.trim()).length
  return (
    <>
      <Form.Group controlId="links">
        <div className="sb-field-head">
          <Form.Label>Links</Form.Label>
          <span className="sb-counter">{linkCount} of 20</span>
        </div>
        <Form.Control as="textarea" rows={3} value={value.links} onChange={set('links')} disabled={disabled}
          isInvalid={!!fieldErrors.links} spellCheck={false}
          placeholder={'your-website.com\ninstagram.com/yourbusiness\nGoogle Maps link'} />
        <Form.Control.Feedback type="invalid">{fieldErrors.links}</Form.Control.Feedback>
        <Form.Text>One per line. Instagram and Facebook often block reading; if that happens, Signboard says so and uses what you typed.</Form.Text>
      </Form.Group>
      <Form.Group className="mt-4" controlId="notes">
        <div className="sb-field-head">
          <Form.Label>Notes</Form.Label>
          <span className="sb-counter">{value.notes.length.toLocaleString()} of 20,000</span>
        </div>
        <Form.Control as="textarea" rows={5} value={value.notes} onChange={set('notes')} disabled={disabled}
          isInvalid={!!fieldErrors.notes} maxLength={20000}
          placeholder="Phone, email, address, opening hours, what you do, what makes you different" />
        <Form.Control.Feedback type="invalid">{fieldErrors.notes}</Form.Control.Feedback>
        <Form.Text>Phone numbers, prices and addresses only ever come from you or a source you can check.</Form.Text>
      </Form.Group>
    </>
  )
}

export default function SiteDetailsForm(props) {
  return (
    <>
      <BasicsFields {...props} />
      <div className="mt-4"><ExtrasFields {...props} /></div>
    </>
  )
}
