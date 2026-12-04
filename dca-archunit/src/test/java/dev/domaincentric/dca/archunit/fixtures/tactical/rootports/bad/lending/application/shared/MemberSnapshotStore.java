package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.member.Member;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.Store;

/** A store that saves the same root its repository saves. */
public interface MemberSnapshotStore extends Store {
  void record(Member member);
}
