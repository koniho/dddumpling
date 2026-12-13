require_relative 'promote-play-production'
def rejects
  begin
    yield
  rescue RuntimeError
    return
  end
  raise 'Expected rejection'
end
notes = 'Approved notes'
target = {'versionCodes' => ['28'], 'status' => 'draft', 'releaseNotes' => [{'language' => 'en-US', 'text' => notes}]}
source = {'track' => 'alpha', 'releases' => [target]}
prior = {'versionCodes' => ['27'], 'status' => 'completed'}
production = {'track' => 'production', 'releases' => [prior]}
result = production_release(source, production, '28', notes)
raise 'Wrong promoted build' unless result['releases'] == [target.merge('status' => 'completed')]
raise 'Source mutated' unless target['status'] == 'draft'
raise 'Not idempotent' unless production_release(source, result, '28', notes) == result
rejects { production_release(source, production, '29', notes) }
rejects { production_release(source, production, '28', 'Unapproved notes') }
rejects { production_release(source, production.merge('track' => 'beta'), '28', notes) }
rejects { production_release(source, production.merge('releases' => [prior.merge('status' => 'inProgress')]), '28', notes) }
rejects { production_release(source, production.merge('releases' => [prior.merge('versionCodes' => ['29'])]), '28', notes) }
rejects { production_release(source.merge('releases' => [target, target]), production, '28', notes) }
puts 'Production promotion guards passed'
beta = {'track' => 'beta', 'releases' => []}
open_release = production_release(source, beta, '28', notes, 'beta')
raise 'Wrong open testing build' unless open_release == result.merge('track' => 'beta')
raise 'Open testing not idempotent' unless production_release(source, open_release, '28', notes, 'beta') == open_release
rejects { production_release(source, beta, '28', notes, 'internal') }
rejects { production_release(source, production, '28', notes, 'beta') }
rejects { production_release(source, beta, '28', 'Unapproved notes', 'beta') }
rejects { production_release(source, beta.merge('releases' => [prior.merge('versionCodes' => ['29'])]), '28', notes, 'beta') }
puts 'Open testing promotion guards passed'

internal = {'track' => 'internal', 'releases' => [target.merge('status' => 'completed')]}
other = {'track' => 'alpha', 'releases' => [prior]}
raise 'Production must use closed testing' unless promotion_source(other, 'production', '28') == other
raise 'Prefer an existing closed release' unless promotion_source(source, 'beta', '28') == source
multi = source.merge('releases' => [target.merge('versionCodes' => %w[27 28])])
raise 'Do not bypass a multi-code release' unless promotion_source(multi, 'beta', '28') == multi
from_internal = promotion_source(other, 'beta', '28') { internal }
raise 'Internal release or notes changed' unless production_release(from_internal, beta, '28', notes, 'beta') == open_release
rejects { promotion_source(other, 'beta', '28') { production } }
rejects { production_release(internal, production, '28', notes) }
rejects { production_release(internal.merge('releases' => [target]), beta, '28', notes, 'beta') }
rejects { production_release(internal, beta, '29', notes, 'beta') }
rejects { production_release(internal, beta, '28', 'Unapproved notes', 'beta') }
puts 'Internal to open testing guards passed'
