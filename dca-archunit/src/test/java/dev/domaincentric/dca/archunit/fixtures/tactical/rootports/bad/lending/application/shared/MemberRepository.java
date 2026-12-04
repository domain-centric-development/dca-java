package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.member.Member;
import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.member.MemberId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.Repository;

public interface MemberRepository extends Repository<Member, MemberId> {}
