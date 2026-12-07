import type { Customer } from '../types/imports'
import { dateTime } from '../utils/format'

export function CustomerTable({ rows }: { rows: Customer[] }) {
  return (
    <div className="table-scroll"><table>
      <thead><tr>
        <th scope="col">Müşteri no</th><th scope="col">Ad soyad</th><th scope="col">T.C. kimlik no</th>
        <th scope="col">E-posta</th><th scope="col">Telefon</th><th scope="col">Doğum tarihi</th>
        <th scope="col">Oluşturulma tarihi</th>
      </tr></thead>
      <tbody>{rows.map((row) => <tr key={row.customerId}>
        <td className="numeric">{row.customerId}</td><td>{row.firstName} {row.lastName}</td>
        <td className="numeric">{row.nationalId}</td><td>{row.email}</td><td>{row.phone}</td>
        <td>{row.birthDate}</td><td>{dateTime(row.createdDate)}</td>
      </tr>)}</tbody>
    </table></div>
  )
}
